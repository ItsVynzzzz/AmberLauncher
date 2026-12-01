package com.israadev.nuxlauncher.core.terminal

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.PatternSyntaxException
import kotlin.random.Random

/*
 * Mesin Terminal Mode Desktop: shell simulasi di dalam aplikasi. Ada sistem berkas maya (home, dokumen, /proc, /etc),
 * variabel, pipa (|), rangkaian (&&, ||, ;), pengalihan (>, >>), glob (*), riwayat (!!), dan Tab. Perintah yang
 * berhubungan dengan launcher (launch, instances, open, top, ps) membaca data nyata lewat [TerminalHost].
 *
 * Aman: tidak menjalankan shell sungguhan, tidak menyentuh berkas HP, tidak memakai jaringan. Tanpa kelas Android
 * supaya bisa diuji sebagai Kotlin biasa. Hasil perintah berupa daftar [TermStep] yang diputar oleh tampilan.
 */

private sealed class VNode(var name: String) {
    var mtime: Long = 0L
}

private class VDir(name: String) : VNode(name) {
    val kids = LinkedHashMap<String, VNode>()
}

private class VFile(
    name: String,
    var text: String = "",
    val dyn: (() -> String)? = null,
    var exec: Boolean = false,
    val onRun: ((Out) -> Unit)? = null
) : VNode(name) {
    fun read(): String = dyn?.invoke() ?: text
}

private class Out {
    val steps = ArrayList<TermStep>()
    val err = HashSet<Int>()

    fun line(l: TermLine) {
        steps += TermStep.Print(l)
    }

    fun say(s: String, color: TermColor = TermColor.Default, bold: Boolean = false) {
        if (s.isEmpty()) {
            line(TermLine.Blank)
        } else {
            for (p in s.split('\n')) line(TermLine.of(p, color, bold))
        }
    }

    fun spans(vararg s: TermSpan) {
        line(TermLine(s.toList()))
    }

    fun fail(s: String) {
        for (p in s.split('\n')) {
            err += steps.size
            steps += TermStep.Print(TermLine.of(p, TermColor.Red))
        }
    }

    fun pause(ms: Long) {
        steps += TermStep.Pause(ms)
    }
}

private class Ctx(val args: List<String>, val stdin: List<String>?, val out: Out)

private class Cmd(
    val name: String,
    val group: String,
    val usage: String,
    val desc: String,
    val hidden: Boolean,
    val run: (Ctx) -> Int
)

private class Item(val text: String, val isOp: Boolean, val glob: Boolean = false)

private class Stage {
    val words = ArrayList<Item>()
    var redir: String? = null
    var target: String? = null
}

private class Pipeline(val stages: List<Stage>, val connector: String)

private class Parsed(val flags: Set<String>, val rest: List<String>)

class TerminalEngine(
    private val host: TerminalHost,
    private val random: Random = Random.Default
) {
    companion object {
        const val RICK_URL = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        private const val USER = "amber"
        private const val HOST_NAME = "amberlauncher"
        private const val HOME = "/home/amber"
        private const val MAX_HISTORY = 300
        private val PROTECTED = listOf(
            listOf("proc"), listOf("etc"), listOf("dev"), listOf("usr"), listOf("bin"), listOf("var"),
            listOf("home", "amber", "instances")
        )
        private val NO_GLOB = setOf("calc", "bc", "grep", "find", "cowsay", "man", "help")
        private val LOGO = """
     ______
    /\    /\
   /  \  /  \
  /____\/____\
  \    /\    /
   \  /  \  /
    \/____\/
""".trim('\n').split('\n')
        private val RAINBOW = listOf(
            TermColor.Red, TermColor.Orange, TermColor.Yellow, TermColor.Green,
            TermColor.Cyan, TermColor.Blue, TermColor.Magenta
        )
        private val FORTUNES = listOf(
            "A creeper is just a very enthusiastic hug.",
            "Allocate less RAM than you think. Your phone also needs memory to exist.",
            "There are 10 kinds of people: those who read binary and those who do not.",
            "It works on my phone.",
            "Have you tried turning the renderer off and on again?",
            "The cake is a lie, but the cake in Minecraft takes 7 bites.",
            "Always dig straight down. (Never dig straight down.)",
            "A watched build never goes green.",
            "Keep your mods updated and your expectations lower.",
            "Today is a good day to start a new world.",
            "Bugs are just undocumented features with commitment issues.",
            "Sleep is optional. Beds are not."
        )
        private val TOYS = mapOf(
            "curl" to "curl: this terminal is offline on purpose. Nothing leaves the app.",
            "wget" to "wget: this terminal is offline on purpose. Nothing leaves the app.",
            "ssh" to "ssh: connection refused. (It is a simulation, and the simulation is offline.)",
            "git" to "git: nothing to commit, your working tree is clean. (There is no tree.)",
            "python" to "Python 0.0.1 (simulated). Type exit() to leave. Just kidding, there is no Python here.",
            "python3" to "Python 0.0.1 (simulated). Type exit() to leave. Just kidding, there is no Python here.",
            "node" to "Welcome to Node.js v0 (simulated). There is no Node.js here.",
            "apt" to "E: Could not open lock file /var/lib/dpkg/lock - are you root? (And also this is a toy.)",
            "apt-get" to "E: Could not open lock file /var/lib/dpkg/lock - are you root? (And also this is a toy.)",
            "pkg" to "pkg: nothing to install in a simulation.",
            "nano" to "nano: not installed. Try: echo \"text\" > file",
            "emacs" to "emacs: you have chosen the wrong side. (Not installed.)"
        )
    }

    private val root = VDir("")
    private var cwd: List<String> = listOf("home", "amber")
    private var oldCwd: List<String> = listOf("home", "amber")
    private val vars = LinkedHashMap<String, String>()
    private val hist = ArrayList<String>()
    private val cmds = LinkedHashMap<String, Cmd>()
    private val bootTime = host.nowMillis()

    init {
        vars["USER"] = USER
        vars["HOME"] = HOME
        vars["SHELL"] = "/bin/amsh"
        vars["HOSTNAME"] = HOST_NAME
        vars["LANG"] = "en_US.UTF-8"
        vars["TERM"] = "xterm-256color"
        vars["PATH"] = "/usr/local/bin:/usr/bin:/bin"
        vars["?"] = "0"
        buildFs()
        registerCommands()
    }

    // ------------------------------------------------------------------ API publik

    fun prompt(): List<TermSpan> = listOf(
        TermSpan("$USER@$HOST_NAME", TermColor.Green, true),
        TermSpan(":", TermColor.Default),
        TermSpan(displayCwd(), TermColor.Blue, true),
        TermSpan("$ ", TermColor.Default)
    )

    fun history(): List<String> = hist

    fun welcome(): List<TermStep> {
        val o = Out()
        o.spans(
            TermSpan("AmberLauncher Terminal", TermColor.Accent, true),
            TermSpan("  v" + host.system().launcherVersion, TermColor.Dim)
        )
        o.say("A tiny simulated shell. Offline and harmless: nothing touches your phone's files.", TermColor.Dim)
        o.say("Type 'help' for commands. Tab completes, Up/Down browse history.", TermColor.Dim)
        o.say("")
        return o.steps
    }

    fun execute(raw: String): List<TermStep> {
        syncInstances()
        val total = Out()
        var line = raw.trim()
        if (line.isEmpty()) return total.steps
        if (line == "!!" || (line.length > 1 && line[0] == '!' && line.substring(1).all { it.isDigit() })) {
            val idx = if (line == "!!") hist.size - 1 else (line.substring(1).toIntOrNull() ?: 0) - 1
            val prev = hist.getOrNull(idx)
            if (prev == null) {
                total.fail("bash: $line: event not found")
                return total.steps
            }
            total.say(prev, TermColor.Dim)
            line = prev
        }
        remember(line)
        if (line.replace(" ", "") == ":(){:|:&};:") {
            total.say("bash: fork: Resource temporarily unavailable")
            total.say("Nice try. The fork bomb was defused by a very tired creeper.", TermColor.Yellow)
            return total.steps
        }
        if (line.startsWith("/")) {
            minecraftCommand(line, total)
            vars["?"] = "0"
            return total.steps
        }
        val items = tokenize(line, total)
        if (items == null) {
            vars["?"] = "2"
            return total.steps
        }
        val pipelines = parse(items, total)
        if (pipelines == null) {
            vars["?"] = "2"
            return total.steps
        }
        var code = 0
        for ((idx, p) in pipelines.withIndex()) {
            val prev = if (idx == 0) ";" else pipelines[idx - 1].connector
            val go = when (prev) {
                "&&" -> code == 0
                "||" -> code != 0
                else -> true
            }
            if (!go) continue
            code = runPipeline(p, total)
            vars["?"] = code.toString()
            if (total.steps.lastOrNull() is TermStep.Exit) break
        }
        vars["?"] = code.toString()
        return total.steps
    }

    fun complete(line: String): TermCompletion {
        syncInstances()
        var cut = line.length
        while (cut > 0 && !(line[cut - 1].isWhitespace() && (cut < 2 || line[cut - 2] != '\\'))) cut--
        val before = line.substring(0, cut)
        val word = line.substring(cut).replace("\\", "")
        val head = before.trim()
        val first = head.isEmpty() || head.endsWith("|") || head.endsWith("&&") || head.endsWith(";") || head.endsWith("||")
        val candidates: List<String>
        if (first && !word.contains('/')) {
            candidates = cmds.values.filter { !it.hidden && it.name.startsWith(word) }.map { it.name }.sorted()
        } else {
            val cmdName = head.split(Regex("\\s+")).firstOrNull { it.isNotEmpty() && !it.startsWith("-") } ?: ""
            candidates = when {
                !first && cmdName == "launch" -> host.instances().map { safeName(it.name) }.filter { it.startsWith(word, true) }
                !first && cmdName == "open" -> listOf("settings", "tasks", "mods", "accounts").filter { it.startsWith(word) }
                !first && (cmdName == "man" || cmdName == "help") -> cmds.values.filter { !it.hidden && it.name.startsWith(word) }.map { it.name }
                else -> pathCandidates(word)
            }.sorted()
        }
        if (candidates.isEmpty()) return TermCompletion(line, emptyList())
        val common = commonPrefix(candidates)
        val one = candidates.size == 1
        var done = escapeSpaces(common)
        if (one && !done.endsWith("/")) done += " "
        val keepWord = line.substring(cut)
        val result = if (escapeSpaces(common).length < keepWord.length && !one) line else before + done
        return TermCompletion(result, if (one) emptyList() else candidates.map { it.substringAfterLast('/', it).ifEmpty { it } })
    }

    // ------------------------------------------------------------------ sistem berkas maya

    private fun buildFs() {
        val now = bootTime
        val home = mkdirs(listOf("home", "amber"))
        val docs = mkdirs(listOf("home", "amber", "Documents"))
        val dl = mkdirs(listOf("home", "amber", "Downloads"))
        mkdirs(listOf("home", "amber", "instances"))
        mkdirs(listOf("tmp"))
        mkdirs(listOf("usr", "bin"))
        mkdirs(listOf("usr", "share"))
        mkdirs(listOf("bin"))
        mkdirs(listOf("var", "log"))
        val etc = mkdirs(listOf("etc"))
        val proc = mkdirs(listOf("proc"))
        val dev = mkdirs(listOf("dev"))
        val log = mkdirs(listOf("var", "log"))

        put(home, "README.md", now, text = "# Welcome to the AmberLauncher terminal\n\n" +
            "This is a small simulated shell that lives inside the launcher.\n" +
            "Nothing here touches your phone's real files, and nothing leaves the app.\n\n" +
            "Try: help, ls, neofetch, instances, launch, top\n")
        put(home, ".bashrc", now, text = "# ~/.bashrc\nexport PS1='\\u@\\h:\\w\\$ '\nalias please=sudo\n")
        put(home, ".secret", now, text = "You found a secret file.\nThere are more secrets in here: cowsay, sl, matrix, hack, creeper.\n" +
            "Minecraft commands work too: /give @s diamond 64\nThe best one is hidden somewhere in ~/Downloads.\n")
        put(docs, "todo.txt", now, text = "[x] install AmberLauncher\n[x] break the terminal on purpose\n" +
            "[ ] find the secret commands\n[ ] actually play some Minecraft\n")
        put(docs, "notes.txt", now, text = "Allocate more RAM, but not too much.\nYour phone also needs RAM to exist.\n")
        put(dl, "free-diamonds.sh", now, exec = true,
            text = "#!/bin/sh\n# Totally legit. Gives you free diamonds and OP. 100% safe.\ndownload hack.exe\nrun hack.exe\n",
            onRun = { o -> rickroll(o) })
        put(etc, "hostname", now, text = "$HOST_NAME\n")
        put(etc, "os-release", now, text = "NAME=\"AmberLauncher Simulated Linux\"\nID=amber\nPRETTY_NAME=\"AmberLauncher Terminal\"\n")
        put(etc, "motd", now, text = "Welcome. Be kind to your creepers.\n")
        put(proc, "version", now, dyn = { "Linux version " + (System.getProperty("os.version") ?: "unknown") + " (amber@launcher) #1 SMP PREEMPT\n" })
        put(proc, "uptime", now, dyn = {
            val s = host.system().uptimeMs / 1000.0
            String.format(Locale.US, "%.2f %.2f\n", s, s * 0.7)
        })
        put(proc, "cpuinfo", now, dyn = {
            val n = host.system().cores.coerceAtLeast(1)
            (0 until n).joinToString("\n") { "processor\t: $it\nmodel name\t: ARM core\n" }
        })
        put(proc, "meminfo", now, dyn = {
            val s = host.system()
            "MemTotal:       ${s.totalRamMb * 1024L} kB\nMemFree:        ${s.freeRamMb * 1024L} kB\nMemAvailable:   ${s.freeRamMb * 1024L} kB\n"
        })
        put(dev, "null", now, text = "")
        put(log, "amber.log", now, text = "[boot] terminal started\n[info] everything is fine\n[warn] creeper spotted near the launcher\n")
    }

    private fun mkdirs(path: List<String>): VDir {
        var d = root
        for (s in path) {
            val existing = d.kids[s]
            if (existing is VDir) {
                d = existing
            } else {
                val n = VDir(s).also { it.mtime = bootTime }
                d.kids[s] = n
                d = n
            }
        }
        return d
    }

    private fun put(
        dir: VDir, name: String, time: Long, text: String = "", dyn: (() -> String)? = null,
        exec: Boolean = false, onRun: ((Out) -> Unit)? = null
    ) {
        dir.kids[name] = VFile(name, text, dyn, exec, onRun).also { it.mtime = time }
    }

    /** Folder instances di home dibangun ulang dari daftar instance yang sebenarnya setiap perintah. */
    private fun syncInstances() {
        val dir = mkdirs(listOf("home", "amber", "instances"))
        dir.kids.clear()
        val seen = HashSet<String>()
        for (i in host.instances()) {
            var n = safeName(i.name)
            if (!seen.add(n)) n = n + "_" + i.id.take(4)
            val d = VDir(n).also { it.mtime = bootTime }
            d.kids["instance.cfg"] = VFile(
                "instance.cfg",
                dyn = { "name=${i.name}\nversion=${i.mcVersion}\nloader=${i.loader}\nid=${i.id}\n" }
            ).also { it.mtime = bootTime }
            d.kids["mods"] = VDir("mods").also { it.mtime = bootTime }
            d.kids["saves"] = VDir("saves").also { it.mtime = bootTime }
            dir.kids[n] = d
        }
        if (find(cwd) !is VDir) cwd = listOf("home", "amber")
    }

    private fun safeName(s: String): String =
        s.trim().replace(Regex("[\\s/\\\\]+"), "_").ifEmpty { "instance" }

    private fun segs(path: String): List<String> {
        val parts = ArrayList<String>()
        if (!path.startsWith("/")) parts.addAll(cwd)
        for (p in path.split('/')) {
            when (p) {
                "", "." -> {}
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.size - 1)
                else -> parts += p
            }
        }
        return parts
    }

    private fun find(s: List<String>): VNode? {
        var n: VNode = root
        for (p in s) {
            n = (n as? VDir)?.kids?.get(p) ?: return null
        }
        return n
    }

    private fun absPath(s: List<String>): String = "/" + s.joinToString("/")

    private fun isProtected(s: List<String>): Boolean {
        if (s.isEmpty()) return true
        return PROTECTED.any { pr -> s.size >= pr.size && s.subList(0, pr.size) == pr }
    }

    private fun displayCwd(): String {
        val h = listOf("home", "amber")
        return when {
            cwd == h -> "~"
            cwd.size > 2 && cwd.subList(0, 2) == h -> "~/" + cwd.drop(2).joinToString("/")
            else -> absPath(cwd)
        }
    }

    private fun deepCopy(n: VNode, newName: String, time: Long): VNode = when (n) {
        is VFile -> VFile(newName, n.read(), null, n.exec, n.onRun).also { it.mtime = time }
        is VDir -> VDir(newName).also { d ->
            d.mtime = time
            for ((k, v) in n.kids) d.kids[k] = deepCopy(v, k, time)
        }
    }

    private fun writeFile(path: String, lines: List<String>, append: Boolean, o: Out): Boolean {
        val s = segs(path)
        if (absPath(s) == "/dev/null") return true
        if (s.isEmpty()) {
            o.fail("bash: $path: Is a directory")
            return false
        }
        if (isProtected(s)) {
            o.fail("bash: $path: Permission denied")
            return false
        }
        val parent = find(s.dropLast(1))
        if (parent !is VDir) {
            o.fail("bash: $path: No such file or directory")
            return false
        }
        val name = s.last()
        val existing = parent.kids[name]
        val body = if (lines.isEmpty()) "" else lines.joinToString("\n") + "\n"
        when (existing) {
            is VDir -> {
                o.fail("bash: $path: Is a directory")
                return false
            }
            is VFile -> {
                existing.text = if (append) existing.read() + body else body
                existing.mtime = host.nowMillis()
            }
            null -> parent.kids[name] = VFile(name, body).also { it.mtime = host.nowMillis() }
        }
        return true
    }

    // ------------------------------------------------------------------ tokenizer dan parser

    /**
     * Variabel tidak diganti saat tokenisasi, karena `X=5; echo $X` harus melihat X yang baru. Di sini hanya ditandai
     * dengan \u0001nama\u0002 dan diganti per perintah oleh [subst] tepat sebelum perintah dijalankan.
     */
    private fun expandVar(src: String, start: Int, sb: StringBuilder): Int {
        var i = start + 1
        if (i >= src.length) {
            sb.append('$')
            return i
        }
        if (src[i] == '?') {
            sb.append('\u0001').append('?').append('\u0002')
            return i + 1
        }
        if (src[i] == '{') {
            val end = src.indexOf('}', i)
            if (end > 0) {
                sb.append('\u0001').append(src.substring(i + 1, end)).append('\u0002')
                return end + 1
            }
            sb.append('$')
            return i
        }
        val st = i
        while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '_')) i++
        if (i == st) {
            sb.append('$')
            return i
        }
        sb.append('\u0001').append(src.substring(st, i)).append('\u0002')
        return i
    }

    private fun subst(s: String): String {
        if (s.indexOf('\u0001') < 0) return s
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\u0001') {
                val end = s.indexOf('\u0002', i)
                if (end > 0) {
                    sb.append(vars[s.substring(i + 1, end)] ?: "")
                    i = end + 1
                    continue
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun tokenize(src: String, o: Out): List<Item>? {
        val items = ArrayList<Item>()
        val sb = StringBuilder()
        var inWord = false
        var glob = false
        var i = 0
        fun flush() {
            if (inWord) {
                items += Item(sb.toString(), false, glob)
                sb.setLength(0)
                inWord = false
                glob = false
            }
        }
        while (i < src.length) {
            val c = src[i]
            when {
                c == '\'' -> {
                    val end = src.indexOf('\'', i + 1)
                    if (end < 0) {
                        o.fail("bash: unexpected EOF while looking for matching `''")
                        return null
                    }
                    sb.append(src, i + 1, end)
                    inWord = true
                    i = end + 1
                }
                c == '"' -> {
                    inWord = true
                    i++
                    var closed = false
                    while (i < src.length) {
                        val d = src[i]
                        if (d == '"') {
                            closed = true
                            i++
                            break
                        }
                        if (d == '\\' && i + 1 < src.length && (src[i + 1] == '"' || src[i + 1] == '\\' || src[i + 1] == '$')) {
                            sb.append(src[i + 1])
                            i += 2
                            continue
                        }
                        if (d == '$') {
                            i = expandVar(src, i, sb)
                            continue
                        }
                        sb.append(d)
                        i++
                    }
                    if (!closed) {
                        o.fail("bash: unexpected EOF while looking for matching `\"'")
                        return null
                    }
                }
                c == '\\' && i + 1 < src.length -> {
                    sb.append(src[i + 1])
                    inWord = true
                    i += 2
                }
                c == '$' -> {
                    inWord = true
                    i = expandVar(src, i, sb)
                }
                c.isWhitespace() -> {
                    flush()
                    i++
                }
                c == '#' && !inWord -> i = src.length
                c == '~' && !inWord && (i + 1 == src.length || src[i + 1] == '/' || src[i + 1].isWhitespace() || src[i + 1] in ";|&>") -> {
                    sb.append(HOME)
                    inWord = true
                    i++
                }
                c == '|' || c == '&' || c == ';' || c == '>' -> {
                    flush()
                    val two = if (i + 1 < src.length) src.substring(i, i + 2) else ""
                    if (two == "||" || two == "&&" || two == ">>") {
                        items += Item(two, true)
                        i += 2
                    } else {
                        items += Item(c.toString(), true)
                        i++
                    }
                }
                else -> {
                    if (c == '*' || c == '?') glob = true
                    sb.append(c)
                    inWord = true
                    i++
                }
            }
        }
        flush()
        return items
    }

    private fun parse(items: List<Item>, o: Out): List<Pipeline>? {
        val result = ArrayList<Pipeline>()
        var stages = ArrayList<Stage>()
        var cur = Stage()
        var pendingRedir: String? = null
        fun bad(tok: String): List<Pipeline>? {
            o.fail("bash: syntax error near unexpected token `$tok'")
            return null
        }
        for (it in items) {
            if (!it.isOp) {
                if (pendingRedir != null) {
                    cur.redir = pendingRedir
                    cur.target = it.text
                    pendingRedir = null
                } else {
                    cur.words += it
                }
                continue
            }
            when (it.text) {
                ">", ">>" -> {
                    if (pendingRedir != null) return bad(it.text)
                    pendingRedir = it.text
                }
                "|" -> {
                    if (pendingRedir != null || cur.words.isEmpty()) return bad("|")
                    stages += cur
                    cur = Stage()
                }
                else -> {
                    if (pendingRedir != null) return bad(it.text)
                    val conn = if (it.text == "&") ";" else it.text
                    if (cur.words.isEmpty() && stages.isEmpty()) {
                        if (conn == ";" && result.isEmpty() && it.text == ";") return bad(";")
                        if (it.text != "&") return bad(it.text)
                        continue
                    }
                    if (cur.words.isEmpty()) return bad(it.text)
                    stages += cur
                    result += Pipeline(stages, conn)
                    stages = ArrayList()
                    cur = Stage()
                }
            }
        }
        if (pendingRedir != null) return bad("newline")
        if (cur.words.isNotEmpty()) {
            stages += cur
            result += Pipeline(stages, ";")
        } else if (stages.isNotEmpty()) {
            return bad("newline")
        }
        return result
    }

    private fun globRegex(p: String): Regex {
        val sb = StringBuilder()
        for (ch in p) {
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append('.')
                else -> sb.append(Regex.escape(ch.toString()))
            }
        }
        return Regex(sb.toString())
    }

    private fun expandGlobs(words: List<Item>): List<String> {
        val result = ArrayList<String>()
        val skip = words.firstOrNull()?.text in NO_GLOB
        for ((i, w) in words.withIndex()) {
            val text = subst(w.text)
            if (!w.glob || i == 0 || skip) {
                result += text
                continue
            }
            val slash = text.lastIndexOf('/')
            val dirPart = if (slash >= 0) text.substring(0, slash + 1) else ""
            val pat = text.substring(slash + 1)
            val dir = find(segs(dirPart.ifEmpty { "." })) as? VDir
            val rx = globRegex(pat)
            val hits = dir?.kids?.keys?.filter { rx.matches(it) && (!it.startsWith(".") || pat.startsWith(".")) }?.sorted().orEmpty()
            if (hits.isEmpty()) result += text else hits.forEach { result += dirPart + it }
        }
        return result
    }

    private fun runPipeline(p: Pipeline, total: Out): Int {
        var stdin: List<String>? = null
        var code = 0
        for ((i, st) in p.stages.withIndex()) {
            val last = i == p.stages.lastIndex
            val words = expandGlobs(st.words)
            val o = Out()
            code = runSimple(words, stdin, o)
            val captured = !last || st.redir != null
            val stdout = ArrayList<String>()
            for ((k, s) in o.steps.withIndex()) {
                when {
                    k in o.err -> total.steps += s
                    captured -> if (s is TermStep.Print) stdout += s.line.plain
                    else -> total.steps += s
                }
            }
            if (last && st.redir != null) {
                val ok = writeFile(subst(st.target ?: ""), stdout, st.redir == ">>", total)
                if (!ok) code = 1
                stdin = null
            } else {
                stdin = stdout
            }
        }
        return code
    }

    private fun runSimple(words: List<String>, stdin: List<String>?, o: Out): Int {
        if (words.isEmpty()) return 0
        val name = words[0]
        val args = words.drop(1)
        if (words.size == 1 && Regex("[A-Za-z_][A-Za-z0-9_]*=.*").matches(name)) {
            vars[name.substringBefore('=')] = name.substringAfter('=')
            return 0
        }
        if (name.startsWith("./") || name.startsWith("/") || name.contains('/')) return runFile(name, o)
        val cmd = cmds[name]
        if (cmd == null) {
            val toy = TOYS[name]
            if (toy != null) {
                o.say(toy, TermColor.Yellow)
                return 0
            }
            o.fail("bash: $name: command not found")
            return 127
        }
        return cmd.run(Ctx(args, stdin, o))
    }

    private fun runFile(path: String, o: Out): Int {
        val n = find(segs(path))
        return when {
            n == null -> {
                o.fail("bash: $path: No such file or directory")
                127
            }
            n is VDir -> {
                o.fail("bash: $path: Is a directory")
                126
            }
            n is VFile && n.exec -> {
                val run = n.onRun
                if (run != null) {
                    run(o)
                } else {
                    for (l in n.read().split('\n')) if (l.isNotEmpty() && !l.startsWith("#")) o.say(l)
                }
                0
            }
            else -> {
                o.fail("bash: $path: Permission denied")
                126
            }
        }
    }

    private fun remember(line: String) {
        if (hist.lastOrNull() != line) hist += line
        while (hist.size > MAX_HISTORY) hist.removeAt(0)
    }

    // ------------------------------------------------------------------ Tab

    private fun pathCandidates(word: String): List<String> {
        val slash = word.lastIndexOf('/')
        val dirPart = if (slash >= 0) word.substring(0, slash + 1) else ""
        val base = word.substring(slash + 1)
        val dir = find(segs(dirPart.ifEmpty { "." })) as? VDir ?: return emptyList()
        return dir.kids.entries
            .filter { it.key.startsWith(base) && (base.startsWith(".") || !it.key.startsWith(".")) }
            .map { dirPart + it.key + (if (it.value is VDir) "/" else "") }
    }

    private fun commonPrefix(list: List<String>): String {
        var p = list.first()
        for (s in list) {
            var k = 0
            while (k < p.length && k < s.length && p[k] == s[k]) k++
            p = p.substring(0, k)
        }
        return p
    }

    private fun escapeSpaces(s: String): String = s.replace(" ", "\\ ")

    // ------------------------------------------------------------------ helper perintah

    private fun parseFlags(args: List<String>): Parsed {
        val f = HashSet<String>()
        val r = ArrayList<String>()
        var end = false
        for (a in args) {
            when {
                !end && a == "--" -> end = true
                !end && a.startsWith("--") && a.length > 2 -> f += a.substring(2)
                !end && a.startsWith("-") && a.length > 1 && !a[1].isDigit() -> a.substring(1).forEach { f += it.toString() }
                else -> r += a
            }
        }
        return Parsed(f, r)
    }

    /** Isi masukan: dari berkas bila ada, kalau tidak dari pipa. Mengembalikan null bila ada berkas yang gagal dibaca. */
    private fun inputLines(c: Ctx, files: List<String>, cmd: String): List<String>? {
        if (files.isEmpty()) return c.stdin ?: emptyList()
        val all = ArrayList<String>()
        var ok = true
        for (f in files) {
            when (val n = find(segs(f))) {
                null -> {
                    c.out.fail("$cmd: $f: No such file or directory")
                    ok = false
                }
                is VDir -> {
                    c.out.fail("$cmd: $f: Is a directory")
                    ok = false
                }
                is VFile -> {
                    val t = n.read()
                    if (t.isNotEmpty()) all.addAll(t.removeSuffix("\n").split('\n'))
                }
            }
        }
        return if (ok) all else null
    }

    private fun nArg(args: List<String>): Pair<Int, List<String>> {
        var n = 10
        val rest = ArrayList<String>()
        var i = 0
        while (i < args.size) {
            val a = args[i]
            when {
                a == "-n" && i + 1 < args.size -> {
                    n = args[i + 1].toIntOrNull() ?: 10
                    i += 2
                }
                a.startsWith("-n") && a.length > 2 -> {
                    n = a.substring(2).toIntOrNull() ?: 10
                    i++
                }
                a.length > 1 && a[0] == '-' && a.substring(1).all { it.isDigit() } -> {
                    n = a.substring(1).toIntOrNull() ?: Int.MAX_VALUE
                    i++
                }
                else -> {
                    rest += a
                    i++
                }
            }
        }
        return n.coerceAtLeast(0) to rest
    }

    private fun formatUptime(ms: Long): String {
        val mins = ms / 60000
        val h = mins / 60
        val m = mins % 60
        return when {
            h >= 24 -> "${h / 24} days, ${h % 24} hours, $m min"
            h > 0 -> "$h hours, $m min"
            else -> "$m min"
        }
    }

    private fun human(kb: Long): String {
        val mb = kb / 1024.0
        return when {
            mb >= 1024 -> String.format(Locale.US, "%.1fG", mb / 1024)
            mb >= 1 -> String.format(Locale.US, "%.0fM", mb)
            else -> "${kb}K"
        }
    }

    private fun fmtNum(d: Double): String {
        if (d.isNaN() || d.isInfinite()) return d.toString()
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return d.toLong().toString()
        return String.format(Locale.US, "%.10f", d).trimEnd('0').trimEnd('.')
    }

    private fun bar(done: Int, width: Int): String {
        val n = (done * width / 100).coerceIn(0, width)
        return "[" + "#".repeat(n) + "-".repeat(width - n) + "] " + done.toString().padStart(3) + "%"
    }

    private fun title(s: String) = s.split('_', '-').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }

    // ------------------------------------------------------------------ pendaftaran perintah

    private fun reg(name: String, group: String, usage: String, desc: String, hidden: Boolean = false, run: (Ctx) -> Int) {
        cmds[name] = Cmd(name, group, usage, desc, hidden, run)
    }

    private fun registerCommands() {
        // Launcher
        reg("launch", "Launcher", "launch <instance>", "Start a Minecraft instance") { cLaunch(it) }
        reg("instances", "Launcher", "instances", "List your instances") { cInstances(it) }
        reg("open", "Launcher", "open <settings|tasks|mods|accounts>", "Open a launcher window or screen") { cOpen(it) }
        reg("amber", "Launcher", "amber [version|instances|launch|open|neofetch]", "About this launcher") { cAmber(it) }
        // Berkas
        reg("ls", "Files", "ls [-la] [path...]", "List directory contents") { cLs(it) }
        reg("cd", "Files", "cd [path|-]", "Change directory") { cCd(it) }
        reg("pwd", "Files", "pwd", "Print working directory") { it.out.say(absPath(cwd)); 0 }
        reg("cat", "Files", "cat [file...]", "Print files") { cCat(it) }
        reg("mkdir", "Files", "mkdir [-p] <dir...>", "Make directories") { cMkdir(it) }
        reg("touch", "Files", "touch <file...>", "Create empty files") { cTouch(it) }
        reg("rm", "Files", "rm [-rf] <path...>", "Remove files") { cRm(it) }
        reg("rmdir", "Files", "rmdir <dir...>", "Remove empty directories") { cRmdir(it) }
        reg("cp", "Files", "cp [-r] <src> <dst>", "Copy files") { cCp(it, false) }
        reg("mv", "Files", "mv <src> <dst>", "Move or rename files") { cCp(it, true) }
        reg("tree", "Files", "tree [path]", "Show a directory tree") { cTree(it) }
        reg("find", "Files", "find [path] [-name pattern] [-type f|d]", "Search for files") { cFind(it) }
        // Teks
        reg("echo", "Text", "echo [-n] [-e] [text...]", "Print text") { cEcho(it) }
        reg("head", "Text", "head [-n N] [file...]", "First lines") { cHead(it, true) }
        reg("tail", "Text", "tail [-n N] [file...]", "Last lines") { cHead(it, false) }
        reg("wc", "Text", "wc [-lwc] [file...]", "Count lines, words, bytes") { cWc(it) }
        reg("grep", "Text", "grep [-ivnc] <pattern> [file...]", "Search text") { cGrep(it) }
        reg("sort", "Text", "sort [-rnu] [file...]", "Sort lines") { cSort(it) }
        reg("uniq", "Text", "uniq [-c] [file...]", "Collapse repeated lines") { cUniq(it) }
        reg("rev", "Text", "rev [file...]", "Reverse each line") { c -> (inputLines(c, c.args, "rev") ?: emptyList()).forEach { c.out.say(it.reversed()) }; 0 }
        reg("tac", "Text", "tac [file...]", "Last line first") { c -> (inputLines(c, c.args, "tac") ?: emptyList()).asReversed().forEach { c.out.say(it) }; 0 }
        reg("seq", "Text", "seq [first] <last>", "Print a sequence of numbers") { cSeq(it) }
        reg("calc", "Text", "calc <expression>", "Calculator: + - * / % ^ ( ) sqrt pi") { cCalc(it) }
        reg("bc", "Text", "bc <expression>", "Same as calc") { cCalc(it) }
        // Sistem
        reg("neofetch", "System", "neofetch", "System summary") { cNeofetch(it) }
        reg("top", "System", "top", "Running processes (snapshot)") { cTop(it) }
        reg("ps", "System", "ps", "Process list") { cPs(it) }
        reg("kill", "System", "kill <pid>", "Send a signal to a process") { cKill(it) }
        reg("free", "System", "free [-mh]", "Memory usage") { cFree(it) }
        reg("df", "System", "df [-h]", "Disk usage") { cDf(it) }
        reg("uname", "System", "uname [-a|-r|-s]", "System information") { cUname(it) }
        reg("uptime", "System", "uptime", "How long the phone has been awake") { cUptime(it) }
        reg("date", "System", "date", "Current date and time") { cDate(it) }
        reg("whoami", "System", "whoami", "Current user") { it.out.say(USER); 0 }
        reg("id", "System", "id", "User identity") { it.out.say("uid=1000($USER) gid=1000($USER) groups=1000($USER),27(sudo)"); 0 }
        reg("hostname", "System", "hostname", "Host name") { it.out.say(HOST_NAME); 0 }
        reg("env", "System", "env", "Show variables") { cEnv(it) }
        reg("printenv", "System", "printenv", "Show variables") { cEnv(it) }
        reg("export", "System", "export NAME=value", "Set a variable") { cExport(it) }
        reg("which", "System", "which <command>", "Locate a command") { cWhich(it) }
        reg("history", "System", "history", "Command history") { c -> hist.forEachIndexed { i, h -> c.out.say(" ${(i + 1).toString().padStart(3)}  $h") }; 0 }
        reg("clear", "System", "clear", "Clear the screen") { it.out.steps += TermStep.Clear; 0 }
        reg("sleep", "System", "sleep <seconds>", "Wait a little") { cSleep(it) }
        reg("true", "System", "true", "Do nothing, successfully") { 0 }
        reg("false", "System", "false", "Do nothing, unsuccessfully") { 1 }
        reg("exit", "System", "exit", "Close the terminal") { c -> c.out.say("logout"); c.out.steps += TermStep.Exit; 0 }
        reg("logout", "System", "logout", "Close the terminal") { c -> c.out.say("logout"); c.out.steps += TermStep.Exit; 0 }
        reg("help", "System", "help [command]", "List commands") { cHelp(it) }
        reg("man", "System", "man <command>", "Show a command's manual") { cMan(it) }
        reg("sudo", "System", "sudo <command>", "Run as administrator") { cSudo(it) }
        reg("ping", "System", "ping <host>", "Ping something (simulated)") { cPing(it) }
        // Seru-seruan
        reg("cowsay", "Fun", "cowsay [text]", "A cow says things") { cCowsay(it) }
        reg("fortune", "Fun", "fortune", "A random thought") { it.out.say(FORTUNES[random.nextInt(FORTUNES.size)]); 0 }
        reg("lolcat", "Fun", "lolcat [text]", "Rainbow text (try: fortune | cowsay | lolcat)") { cLolcat(it) }
        reg("sl", "Fun", "sl", "A little train") { cSl(it) }
        reg("matrix", "Fun", "matrix", "Falling code") { cMatrix(it) }
        reg("hack", "Fun", "hack", "Look like a movie hacker") { cHack(it) }
        reg("yes", "Fun", "yes [text]", "Say yes, a lot") { c -> repeat(12) { c.out.say(c.args.joinToString(" ").ifEmpty { "y" }) }; 0 }
        // Rahasia (tidak ada di help dan Tab)
        reg("rickroll", "Secret", "rickroll", "", true) { rickroll(it.out); 0 }
        reg("nggyu", "Secret", "nggyu", "", true) { rickroll(it.out); 0 }
        reg("creeper", "Secret", "creeper", "", true) { cCreeper(it) }
        reg("herobrine", "Secret", "herobrine", "", true) { cHerobrine(it) }
        reg("konami", "Secret", "konami", "", true) { cKonami(it) }
        reg("xyzzy", "Secret", "xyzzy", "", true) { it.out.say("Nothing happens."); 0 }
        reg("42", "Secret", "42", "", true) { it.out.say("The answer to life, the universe, and everything. Now, what was the question?"); 0 }
        reg("vim", "Secret", "vim", "", true) { cVim(it) }
        reg(":q", "Secret", ":q", "", true) { it.out.say("You escaped vim. Legend."); 0 }
        reg(":q!", "Secret", ":q!", "", true) { it.out.say("You escaped vim. Legend."); 0 }
        reg(":wq", "Secret", ":wq", "", true) { it.out.say("You escaped vim. Legend."); 0 }
        reg("make", "Secret", "make", "", true) { c ->
            if (c.args.joinToString(" ") == "coffee") {
                c.out.fail("HTTP 418: I'm a teapot.")
                1
            } else {
                c.out.fail("make: *** No targets specified and no makefile found.  Stop.")
                2
            }
        }
    }

    // ------------------------------------------------------------------ perintah: launcher

    private fun findInstance(q: String): List<TermInstance> {
        val all = host.instances()
        val exact = all.filter { it.id.equals(q, true) || it.name.equals(q, true) || safeName(it.name).equals(q, true) }
        if (exact.isNotEmpty()) return exact
        val l = q.lowercase()
        return all.filter { it.name.lowercase().contains(l) || safeName(it.name).lowercase().contains(l) }
    }

    private fun cLaunch(c: Ctx): Int {
        val q = c.args.joinToString(" ").trim()
        if (q.isEmpty()) {
            c.out.fail("usage: launch <instance>    (see: instances)")
            return 2
        }
        val hits = findInstance(q)
        return when {
            hits.isEmpty() -> {
                c.out.fail("launch: no instance matches '$q'. Try: instances")
                1
            }
            hits.size > 1 -> {
                c.out.fail("launch: '$q' matches more than one instance: " + hits.joinToString(", ") { it.name })
                1
            }
            else -> {
                val i = hits[0]
                c.out.spans(
                    TermSpan("Starting ", TermColor.Default),
                    TermSpan(i.name, TermColor.Accent, true),
                    TermSpan("  (${i.mcVersion}, ${i.loader})", TermColor.Dim)
                )
                c.out.pause(350)
                c.out.steps += TermStep.Launch(i.id)
                0
            }
        }
    }

    private fun cInstances(c: Ctx): Int {
        val all = host.instances()
        if (all.isEmpty()) {
            c.out.say("No instances yet. Create one from the launcher first.", TermColor.Dim)
            return 0
        }
        val w = all.maxOf { it.name.length }.coerceAtLeast(4)
        c.out.say("  #  " + "NAME".padEnd(w) + "  VERSION   LOADER", TermColor.Dim)
        all.forEachIndexed { n, i ->
            c.out.spans(
                TermSpan("  " + (n + 1).toString().padEnd(3), TermColor.Dim),
                TermSpan(i.name.padEnd(w), TermColor.Accent, true),
                TermSpan("  " + i.mcVersion.padEnd(8) + "  " + i.loader, TermColor.Default)
            )
        }
        return 0
    }

    private fun cOpen(c: Ctx): Int {
        val a = c.args.firstOrNull()
        val target = when (a) {
            "settings", "pengaturan" -> "settings"
            "tasks", "taskmgr", "task-manager" -> "tasks"
            "mods", "mod" -> "mods"
            "accounts", "account", "akun" -> "accounts"
            else -> null
        }
        if (target == null) {
            c.out.fail("usage: open <settings|tasks|mods|accounts>")
            return 2
        }
        c.out.say("Opening $target...", TermColor.Dim)
        c.out.steps += TermStep.OpenWindow(target)
        return 0
    }

    private fun cAmber(c: Ctx): Int {
        val sub = c.args.firstOrNull()
        val s = host.system()
        return when (sub) {
            null -> {
                c.out.spans(TermSpan("AmberLauncher", TermColor.Accent, true), TermSpan("  v" + s.launcherVersion, TermColor.Dim))
                c.out.say("Subcommands: version, instances, launch <name>, open <window>, neofetch", TermColor.Dim)
                0
            }
            "version" -> {
                c.out.say("AmberLauncher " + s.launcherVersion)
                0
            }
            "instances" -> cInstances(Ctx(c.args.drop(1), c.stdin, c.out))
            "launch" -> cLaunch(Ctx(c.args.drop(1), c.stdin, c.out))
            "open" -> cOpen(Ctx(c.args.drop(1), c.stdin, c.out))
            "neofetch" -> cNeofetch(Ctx(c.args.drop(1), c.stdin, c.out))
            else -> {
                c.out.fail("amber: unknown subcommand '$sub'")
                2
            }
        }
    }

    // ------------------------------------------------------------------ perintah: berkas

    private fun lsLine(name: String, n: VNode): TermSpan = when {
        n is VDir -> TermSpan(name, TermColor.Blue, true)
        n is VFile && n.exec -> TermSpan(name, TermColor.Green, true)
        else -> TermSpan(name, TermColor.Default)
    }

    private fun sizeOf(n: VNode): Long = if (n is VFile) n.read().toByteArray().size.toLong() else 4096L

    private fun ls(entries: List<Pair<String, VNode>>, long: Boolean, o: Out) {
        if (!long) {
            if (entries.isEmpty()) return
            val spans = ArrayList<TermSpan>()
            entries.forEachIndexed { i, (name, n) ->
                if (i > 0) spans += TermSpan("  ")
                spans += lsLine(name, n)
            }
            o.line(TermLine(spans))
            return
        }
        val fmt = SimpleDateFormat("MMM d HH:mm", Locale.US)
        val w = entries.maxOfOrNull { sizeOf(it.second).toString().length } ?: 1
        for ((name, n) in entries) {
            val perms = when {
                n is VDir -> "drwxr-xr-x"
                n is VFile && n.exec -> "-rwxr-xr-x"
                else -> "-rw-r--r--"
            }
            val head = perms + " 1 $USER $USER " + sizeOf(n).toString().padStart(w) + " " + fmt.format(Date(n.mtime)).padEnd(12) + " "
            o.line(TermLine(listOf(TermSpan(head, TermColor.Dim), lsLine(name, n))))
        }
    }

    private fun cLs(c: Ctx): Int {
        val p = parseFlags(c.args)
        val long = "l" in p.flags
        val all = "a" in p.flags || "A" in p.flags
        val targets = p.rest.ifEmpty { listOf(".") }
        var code = 0
        val files = ArrayList<Pair<String, VNode>>()
        val dirs = ArrayList<Pair<String, VDir>>()
        for (t in targets) {
            when (val n = find(segs(t))) {
                null -> {
                    c.out.fail("ls: cannot access '$t': No such file or directory")
                    code = 2
                }
                is VFile -> files += t to n
                is VDir -> dirs += t to n
            }
        }
        if (files.isNotEmpty()) ls(files, long, c.out)
        for ((i, d) in dirs.withIndex()) {
            if (targets.size > 1) {
                if (i > 0 || files.isNotEmpty()) c.out.say("")
                c.out.say(d.first + ":")
            }
            val entries = d.second.kids.entries
                .filter { all || !it.key.startsWith(".") }
                .sortedBy { it.key.lowercase() }
                .map { it.key to it.value }
            if (long) c.out.say("total ${entries.size * 4}", TermColor.Dim)
            ls(entries, long, c.out)
        }
        return code
    }

    private fun cCd(c: Ctx): Int {
        val t = c.args.firstOrNull()
        val target = when (t) {
            null -> listOf("home", "amber")
            "-" -> oldCwd
            else -> segs(t)
        }
        val n = find(target)
        return when {
            n == null -> {
                c.out.fail("bash: cd: $t: No such file or directory")
                1
            }
            n !is VDir -> {
                c.out.fail("bash: cd: $t: Not a directory")
                1
            }
            else -> {
                if (t == "-") c.out.say(absPath(target))
                oldCwd = cwd
                cwd = target
                0
            }
        }
    }

    private fun cCat(c: Ctx): Int {
        if (c.args.isEmpty()) {
            c.stdin?.forEach { c.out.say(it) }
            return 0
        }
        var code = 0
        for (f in c.args) {
            when (val n = find(segs(f))) {
                null -> {
                    c.out.fail("cat: $f: No such file or directory")
                    code = 1
                }
                is VDir -> {
                    c.out.fail("cat: $f: Is a directory")
                    code = 1
                }
                is VFile -> {
                    val t = n.read()
                    if (t.isNotEmpty()) t.removeSuffix("\n").split('\n').forEach { c.out.say(it) }
                }
            }
        }
        return code
    }

    private fun cMkdir(c: Ctx): Int {
        val p = parseFlags(c.args)
        if (p.rest.isEmpty()) {
            c.out.fail("mkdir: missing operand")
            return 1
        }
        var code = 0
        for (d in p.rest) {
            val s = segs(d)
            when {
                s.isEmpty() || isProtected(s) && find(s) == null -> {
                    c.out.fail("mkdir: cannot create directory '$d': Permission denied")
                    code = 1
                }
                find(s) != null -> if ("p" !in p.flags) {
                    c.out.fail("mkdir: cannot create directory '$d': File exists")
                    code = 1
                }
                "p" in p.flags -> mkdirs(s).also { it.mtime = host.nowMillis() }
                find(s.dropLast(1)) !is VDir -> {
                    c.out.fail("mkdir: cannot create directory '$d': No such file or directory")
                    code = 1
                }
                else -> (find(s.dropLast(1)) as VDir).kids[s.last()] = VDir(s.last()).also { it.mtime = host.nowMillis() }
            }
        }
        return code
    }

    private fun cTouch(c: Ctx): Int {
        if (c.args.isEmpty()) {
            c.out.fail("touch: missing file operand")
            return 1
        }
        var code = 0
        for (f in c.args) {
            val s = segs(f)
            val existing = find(s)
            when {
                existing != null -> existing.mtime = host.nowMillis()
                s.isEmpty() || isProtected(s) -> {
                    c.out.fail("touch: cannot touch '$f': Permission denied")
                    code = 1
                }
                else -> if (!writeFile(f, emptyList(), false, Out())) {
                    c.out.fail("touch: cannot touch '$f': No such file or directory")
                    code = 1
                }
            }
        }
        return code
    }

    private fun removeNode(s: List<String>) {
        (find(s.dropLast(1)) as? VDir)?.kids?.remove(s.last())
    }

    private fun cRm(c: Ctx): Int {
        val p = parseFlags(c.args)
        val rec = "r" in p.flags || "R" in p.flags || "recursive" in p.flags
        val force = "f" in p.flags
        if (p.rest.isEmpty()) {
            if (!force) c.out.fail("rm: missing operand")
            return if (force) 0 else 1
        }
        var code = 0
        for (f in p.rest) {
            val s = segs(f)
            if (s.isEmpty()) {
                if ("no-preserve-root" in p.flags && rec) {
                    fakeWipe(c.out)
                    return 0
                }
                c.out.fail("rm: it is dangerous to operate recursively on '/'\nrm: use --no-preserve-root to override this failsafe")
                return 1
            }
            val n = find(s)
            when {
                n == null -> if (!force) {
                    c.out.fail("rm: cannot remove '$f': No such file or directory")
                    code = 1
                }
                isProtected(s) -> {
                    c.out.fail("rm: cannot remove '$f': Permission denied")
                    code = 1
                }
                n is VDir && !rec -> {
                    c.out.fail("rm: cannot remove '$f': Is a directory")
                    code = 1
                }
                cwd.size >= s.size && cwd.subList(0, s.size) == s -> {
                    c.out.fail("rm: cannot remove '$f': Device or resource busy (you are inside it)")
                    code = 1
                }
                else -> removeNode(s)
            }
        }
        return code
    }

    private fun cRmdir(c: Ctx): Int {
        var code = 0
        for (f in c.args) {
            val s = segs(f)
            val n = find(s)
            when {
                n == null -> {
                    c.out.fail("rmdir: failed to remove '$f': No such file or directory")
                    code = 1
                }
                n !is VDir -> {
                    c.out.fail("rmdir: failed to remove '$f': Not a directory")
                    code = 1
                }
                isProtected(s) -> {
                    c.out.fail("rmdir: failed to remove '$f': Permission denied")
                    code = 1
                }
                n.kids.isNotEmpty() -> {
                    c.out.fail("rmdir: failed to remove '$f': Directory not empty")
                    code = 1
                }
                else -> removeNode(s)
            }
        }
        return code
    }

    private fun cCp(c: Ctx, move: Boolean): Int {
        val name = if (move) "mv" else "cp"
        val p = parseFlags(c.args)
        if (p.rest.size < 2) {
            c.out.fail("$name: missing file operand")
            return 1
        }
        val dstArg = p.rest.last()
        val dstSegs = segs(dstArg)
        val dstNode = find(dstSegs)
        val sources = p.rest.dropLast(1)
        if (sources.size > 1 && dstNode !is VDir) {
            c.out.fail("$name: target '$dstArg' is not a directory")
            return 1
        }
        var code = 0
        for (src in sources) {
            val s = segs(src)
            val n = find(s)
            if (n == null) {
                c.out.fail("$name: cannot stat '$src': No such file or directory")
                code = 1
                continue
            }
            if (s.isEmpty()) {
                c.out.fail("$name: cannot ${if (move) "move" else "copy"} '/': Permission denied")
                code = 1
                continue
            }
            if (n is VDir && !move && "r" !in p.flags && "R" !in p.flags) {
                c.out.fail("cp: -r not specified; omitting directory '$src'")
                code = 1
                continue
            }
            if (move && (isProtected(s))) {
                c.out.fail("mv: cannot move '$src': Permission denied")
                code = 1
                continue
            }
            val targetSegs = if (dstNode is VDir) dstSegs + s.last() else dstSegs
            if (targetSegs.isEmpty() || isProtected(targetSegs)) {
                c.out.fail("$name: cannot create '$dstArg': Permission denied")
                code = 1
                continue
            }
            val parent = find(targetSegs.dropLast(1)) as? VDir
            if (parent == null) {
                c.out.fail("$name: cannot create '$dstArg': No such file or directory")
                code = 1
                continue
            }
            if (n is VDir && targetSegs.size >= s.size && targetSegs.subList(0, s.size) == s) {
                c.out.fail("$name: cannot copy '$src' into itself")
                code = 1
                continue
            }
            val copy = deepCopy(n, targetSegs.last(), host.nowMillis())
            if (move) removeNode(s)
            parent.kids[targetSegs.last()] = copy
        }
        return code
    }

    private fun cTree(c: Ctx): Int {
        val t = c.args.firstOrNull() ?: "."
        val n = find(segs(t))
        if (n == null) {
            c.out.fail("$t [error opening dir]")
            return 2
        }
        c.out.spans(TermSpan(t, TermColor.Blue, true))
        var dirs = 0
        var files = 0
        fun walk(d: VDir, prefix: String) {
            val kids = d.kids.entries.filter { !it.key.startsWith(".") }.sortedBy { it.key.lowercase() }
            kids.forEachIndexed { i, (name, node) ->
                val last = i == kids.lastIndex
                c.out.line(TermLine(listOf(TermSpan(prefix + (if (last) "`-- " else "|-- "), TermColor.Dim), lsLine(name, node))))
                if (node is VDir) {
                    dirs++
                    walk(node, prefix + (if (last) "    " else "|   "))
                } else {
                    files++
                }
            }
        }
        if (n is VDir) walk(n, "")
        c.out.say("")
        c.out.say("$dirs directories, $files files", TermColor.Dim)
        return 0
    }

    private fun cFind(c: Ctx): Int {
        var start = "."
        var pattern: Regex? = null
        var type: Char? = null
        var i = 0
        val args = c.args
        if (args.isNotEmpty() && !args[0].startsWith("-")) {
            start = args[0]
            i = 1
        }
        while (i < args.size) {
            when (args[i]) {
                "-name" -> {
                    pattern = globRegex(args.getOrNull(i + 1) ?: "*")
                    i += 2
                }
                "-type" -> {
                    type = args.getOrNull(i + 1)?.firstOrNull()
                    i += 2
                }
                else -> {
                    c.out.fail("find: unknown predicate '${args[i]}'")
                    return 1
                }
            }
        }
        val n = find(segs(start))
        if (n == null) {
            c.out.fail("find: '$start': No such file or directory")
            return 1
        }
        var count = 0
        fun walk(node: VNode, path: String) {
            val isDir = node is VDir
            val okType = type == null || (type == 'd' && isDir) || (type == 'f' && !isDir)
            val okName = pattern == null || pattern!!.matches(path.substringAfterLast('/'))
            if (okType && okName && count < 200) {
                c.out.say(path)
                count++
            }
            if (node is VDir) {
                for ((k, v) in node.kids.entries.sortedBy { it.key.lowercase() }) {
                    walk(v, (if (path.endsWith("/")) path else "$path/") + k)
                }
            }
        }
        walk(n, start)
        return 0
    }

    // ------------------------------------------------------------------ perintah: teks

    private fun cEcho(c: Ctx): Int {
        var args = c.args
        var esc = false
        while (args.isNotEmpty() && (args[0] == "-n" || args[0] == "-e" || args[0] == "-ne" || args[0] == "-en")) {
            if (args[0].contains('e')) esc = true
            args = args.drop(1)
        }
        var text = args.joinToString(" ")
        if (esc) text = text.replace("\\t", "\t").replace("\\\\", "\\")
        if (esc) {
            for (l in text.split("\\n")) c.out.say(l)
        } else {
            c.out.say(text)
        }
        return 0
    }

    private fun cHead(c: Ctx, head: Boolean): Int {
        val (n, files) = nArg(c.args)
        val lines = inputLines(c, files, if (head) "head" else "tail") ?: return 1
        val pick = if (head) lines.take(n) else lines.takeLast(n)
        pick.forEach { c.out.say(it) }
        return 0
    }

    private fun cWc(c: Ctx): Int {
        val p = parseFlags(c.args)
        val lines = inputLines(c, p.rest, "wc") ?: return 1
        val l = lines.size
        val w = lines.sumOf { it.trim().split(Regex("\\s+")).count { s -> s.isNotEmpty() } }
        val b = lines.sumOf { it.toByteArray().size + 1 }
        val all = "l" !in p.flags && "w" !in p.flags && "c" !in p.flags
        val parts = ArrayList<String>()
        if (all || "l" in p.flags) parts += l.toString().padStart(7)
        if (all || "w" in p.flags) parts += w.toString().padStart(7)
        if (all || "c" in p.flags) parts += b.toString().padStart(7)
        c.out.say(parts.joinToString("") + (if (p.rest.size == 1) " " + p.rest[0] else ""))
        return 0
    }

    private fun cGrep(c: Ctx): Int {
        val p = parseFlags(c.args)
        if (p.rest.isEmpty()) {
            c.out.fail("usage: grep [-ivnc] <pattern> [file...]")
            return 2
        }
        val pat = p.rest[0]
        val files = p.rest.drop(1)
        val ci = "i" in p.flags
        val rx = try {
            Regex(pat, if (ci) setOf(RegexOption.IGNORE_CASE) else emptySet())
        } catch (_: PatternSyntaxException) {
            Regex(Regex.escape(pat), if (ci) setOf(RegexOption.IGNORE_CASE) else emptySet())
        }
        val lines = inputLines(c, files, "grep") ?: return 2
        var hits = 0
        lines.forEachIndexed { i, line ->
            val m = rx.containsMatchIn(line)
            if (m != ("v" in p.flags)) {
                hits++
                if ("c" in p.flags) return@forEachIndexed
                val spans = ArrayList<TermSpan>()
                if ("n" in p.flags) spans += TermSpan("${i + 1}:", TermColor.Green)
                if ("v" in p.flags) {
                    spans += TermSpan(line)
                } else {
                    var last = 0
                    for (mm in rx.findAll(line)) {
                        if (mm.value.isEmpty()) continue
                        if (mm.range.first > last) spans += TermSpan(line.substring(last, mm.range.first))
                        spans += TermSpan(mm.value, TermColor.Red, true)
                        last = mm.range.last + 1
                    }
                    if (last < line.length) spans += TermSpan(line.substring(last))
                }
                c.out.line(TermLine(spans))
            }
        }
        if ("c" in p.flags) c.out.say(hits.toString())
        return if (hits > 0) 0 else 1
    }

    private fun cSort(c: Ctx): Int {
        val p = parseFlags(c.args)
        var lines = inputLines(c, p.rest, "sort") ?: return 1
        lines = if ("n" in p.flags) {
            lines.sortedBy { Regex("-?\\d+(\\.\\d+)?").find(it)?.value?.toDoubleOrNull() ?: 0.0 }
        } else {
            lines.sorted()
        }
        if ("r" in p.flags) lines = lines.reversed()
        if ("u" in p.flags) lines = lines.distinct()
        lines.forEach { c.out.say(it) }
        return 0
    }

    private fun cUniq(c: Ctx): Int {
        val p = parseFlags(c.args)
        val lines = inputLines(c, p.rest, "uniq") ?: return 1
        var i = 0
        while (i < lines.size) {
            var j = i
            while (j + 1 < lines.size && lines[j + 1] == lines[i]) j++
            val n = j - i + 1
            c.out.say(if ("c" in p.flags) n.toString().padStart(7) + " " + lines[i] else lines[i])
            i = j + 1
        }
        return 0
    }

    private fun cSeq(c: Ctx): Int {
        val nums = c.args.mapNotNull { it.toLongOrNull() }
        if (nums.isEmpty() || nums.size != c.args.size) {
            c.out.fail("usage: seq [first] <last>")
            return 1
        }
        val (a, b) = if (nums.size == 1) 1L to nums[0] else nums[0] to nums[1]
        if (a !in -1_000_000_000L..1_000_000_000L || b !in -1_000_000_000L..1_000_000_000L || b - a > 500) {
            c.out.fail("seq: that is a lot of numbers. Try a smaller range (max 500).")
            return 1
        }
        var x = a
        while (x <= b) {
            c.out.say(x.toString())
            x++
        }
        return 0
    }

    private fun cCalc(c: Ctx): Int {
        val expr = c.args.joinToString(" ").ifBlank { c.stdin?.firstOrNull() ?: "" }
        if (expr.isBlank()) {
            c.out.fail("usage: calc <expression>   e.g. calc 2*(3+4)")
            return 1
        }
        return try {
            c.out.say(fmtNum(Calc(expr).eval()))
            0
        } catch (e: ArithmeticException) {
            c.out.fail("calc: " + (e.message ?: "error"))
            1
        } catch (e: IllegalArgumentException) {
            c.out.fail("calc: syntax error (" + (e.message ?: "?") + ")")
            1
        }
    }

    // ------------------------------------------------------------------ perintah: sistem

    private fun cNeofetch(c: Ctx): Int {
        val s = host.system()
        val used = s.totalRamMb - s.freeRamMb
        val info = ArrayList<Pair<String, String>>()
        info += "OS" to "Android ${s.androidRelease} (API ${s.sdk})"
        info += "Host" to s.model
        info += "Kernel" to (System.getProperty("os.version") ?: "unknown")
        info += "Uptime" to formatUptime(s.uptimeMs)
        info += "Shell" to "amsh 1.0"
        info += "Launcher" to "AmberLauncher ${s.launcherVersion}"
        info += "CPU" to "${s.cores} cores"
        info += "Memory" to "${used}MiB / ${s.totalRamMb}MiB"
        if (s.storageTotalMb > 0) info += "Disk" to human((s.storageTotalMb - s.storageFreeMb) * 1024) + " / " + human(s.storageTotalMb * 1024)
        if (s.batteryPercent >= 0) info += "Battery" to "${s.batteryPercent}%"
        info += "Language" to s.language
        val rows = maxOf(LOGO.size, info.size + 2)
        for (r in 0 until rows) {
            val logo = (LOGO.getOrNull(r) ?: "").padEnd(20)
            val spans = ArrayList<TermSpan>()
            spans += TermSpan(logo, TermColor.Orange, true)
            when {
                r == 0 -> {
                    spans += TermSpan(USER, TermColor.Accent, true)
                    spans += TermSpan("@")
                    spans += TermSpan(HOST_NAME, TermColor.Accent, true)
                }
                r == 1 -> spans += TermSpan("-".repeat(USER.length + HOST_NAME.length + 1), TermColor.Dim)
                r - 2 < info.size -> {
                    spans += TermSpan(info[r - 2].first, TermColor.Accent, true)
                    spans += TermSpan(": " + info[r - 2].second)
                }
            }
            c.out.line(TermLine(spans))
        }
        c.out.line(TermLine(listOf(TermSpan(" ".repeat(20))) + listOf(
            TermColor.Red, TermColor.Orange, TermColor.Yellow, TermColor.Green, TermColor.Cyan, TermColor.Blue, TermColor.Magenta
        ).map { TermSpan("###", it) }))
        return 0
    }

    private fun cTop(c: Ctx): Int {
        val s = host.system()
        val procs = host.processes().sortedByDescending { it.cpuPercent }
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        val total = procs.sumOf { it.cpuPercent.toDouble() }
        c.out.say("top - ${fmt.format(Date(host.nowMillis()))} up ${formatUptime(s.uptimeMs)},  1 user  (snapshot)", TermColor.Dim)
        c.out.say("Tasks: ${procs.size} total")
        c.out.say(String.format(Locale.US, "%%Cpu(s): %.1f us (of ${s.cores} cores)", total))
        c.out.say("MiB Mem : ${s.totalRamMb} total, ${s.freeRamMb} free, ${s.totalRamMb - s.freeRamMb} used")
        c.out.say("")
        c.out.say("  PID USER       %CPU   RES(MB) COMMAND", TermColor.Dim, true)
        for (p in procs) {
            c.out.say(
                p.pid.toString().padStart(5) + " " + USER.padEnd(8) + String.format(Locale.US, "%6.1f", p.cpuPercent) +
                    p.rssMb.toString().padStart(10) + " " + p.name
            )
        }
        return 0
    }

    private fun cPs(c: Ctx): Int {
        c.out.say("  PID TTY          TIME CMD", TermColor.Dim, true)
        for (p in host.processes()) c.out.say(p.pid.toString().padStart(5) + " pts/0    00:00:00 " + p.name)
        return 0
    }

    private fun cKill(c: Ctx): Int {
        val a = c.args.firstOrNull { !it.startsWith("-") }
        if (a == null) {
            c.out.fail("kill: usage: kill [-9] <pid>   (to end the game, use the Task Manager: open tasks)")
            return 2
        }
        c.out.fail("bash: kill: ($a) - Operation not permitted. Use the Task Manager instead: open tasks")
        return 1
    }

    private fun cFree(c: Ctx): Int {
        val p = parseFlags(c.args)
        val s = host.system()
        val used = (s.totalRamMb - s.freeRamMb).toLong()
        fun f(mb: Long): String = when {
            "h" in p.flags -> if (mb >= 1024) String.format(Locale.US, "%.1fGi", mb / 1024.0) else "${mb}Mi"
            "m" in p.flags -> mb.toString()
            else -> (mb * 1024).toString()
        }
        val w = 12
        c.out.say("".padEnd(8) + "total".padStart(w) + "used".padStart(w) + "free".padStart(w) + "available".padStart(w), TermColor.Dim, true)
        c.out.say("Mem:".padEnd(8) + f(s.totalRamMb.toLong()).padStart(w) + f(used).padStart(w) + f(s.freeRamMb.toLong()).padStart(w) + f(s.freeRamMb.toLong()).padStart(w))
        c.out.say("Swap:".padEnd(8) + f(0).padStart(w) + f(0).padStart(w) + f(0).padStart(w))
        return 0
    }

    private fun cDf(c: Ctx): Int {
        val p = parseFlags(c.args)
        val s = host.system()
        val total = s.storageTotalMb
        val free = s.storageFreeMb
        fun f(mb: Long): String = if ("h" in p.flags) human(mb * 1024) else (mb * 1024).toString()
        c.out.say("Filesystem".padEnd(16) + "Size".padStart(9) + "Used".padStart(9) + "Avail".padStart(9) + "Use%".padStart(6) + " Mounted on", TermColor.Dim, true)
        val pct = if (total > 0) ((total - free) * 100 / total).toInt() else 0
        c.out.say("/dev/block/data".padEnd(16) + f(total).padStart(9) + f(total - free).padStart(9) + f(free).padStart(9) + "$pct%".padStart(6) + " /data")
        return 0
    }

    private fun cUname(c: Ctx): Int {
        val kernel = System.getProperty("os.version") ?: "unknown"
        val p = parseFlags(c.args)
        c.out.say(
            when {
                "a" in p.flags -> "Linux $HOST_NAME $kernel #1 SMP PREEMPT aarch64 Android"
                "r" in p.flags -> kernel
                else -> "Linux"
            }
        )
        return 0
    }

    private fun cUptime(c: Ctx): Int {
        val s = host.system()
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        c.out.say(" ${fmt.format(Date(host.nowMillis()))} up ${formatUptime(s.uptimeMs)},  1 user,  load average: 0.12, 0.08, 0.05")
        return 0
    }

    private fun cDate(c: Ctx): Int {
        c.out.say(SimpleDateFormat("EEE MMM d HH:mm:ss zzz yyyy", Locale.US).format(Date(host.nowMillis())))
        return 0
    }

    private fun cEnv(c: Ctx): Int {
        for ((k, v) in vars) if (k != "?") c.out.say("$k=$v")
        return 0
    }

    private fun cExport(c: Ctx): Int {
        for (a in c.args) {
            if (a.contains('=')) vars[a.substringBefore('=')] = a.substringAfter('=')
        }
        return 0
    }

    private fun cWhich(c: Ctx): Int {
        var code = 0
        for (a in c.args) {
            if (cmds[a]?.hidden == false) c.out.say("/usr/bin/$a") else code = 1
        }
        return code
    }

    private fun cSleep(c: Ctx): Int {
        val s = c.args.firstOrNull()?.toDoubleOrNull()
        if (s == null || s < 0) {
            c.out.fail("sleep: missing operand")
            return 1
        }
        c.out.pause((s.coerceAtMost(5.0) * 1000).toLong())
        return 0
    }

    private fun cHelp(c: Ctx): Int {
        val q = c.args.firstOrNull()
        if (q != null) return cMan(c)
        c.out.spans(TermSpan("AmberLauncher terminal", TermColor.Accent, true), TermSpan("  - commands", TermColor.Dim))
        for ((group, list) in cmds.values.filter { !it.hidden }.groupBy { it.group }) {
            c.out.spans(TermSpan(group, TermColor.Yellow, true))
            c.out.say("  " + list.joinToString("  ") { it.name })
        }
        c.out.say("")
        c.out.say("'man <command>' shows usage. Pipes (|), && || ;, > >> and * work like a real shell.", TermColor.Dim)
        c.out.say("psst... a few commands are not listed here.", TermColor.Dim)
        return 0
    }

    private fun cMan(c: Ctx): Int {
        val q = c.args.firstOrNull()
        if (q == null) {
            c.out.fail("What manual page do you want? Try: man ls")
            return 1
        }
        val cmd = cmds[q]
        if (cmd == null || cmd.hidden) {
            c.out.fail("No manual entry for $q")
            return 1
        }
        c.out.spans(TermSpan("NAME", TermColor.Yellow, true))
        c.out.say("    ${cmd.name} - ${cmd.desc}")
        c.out.spans(TermSpan("USAGE", TermColor.Yellow, true))
        c.out.say("    ${cmd.usage}")
        return 0
    }

    private fun cSudo(c: Ctx): Int {
        if (c.args.isEmpty()) {
            c.out.fail("usage: sudo <command>")
            return 1
        }
        val joined = c.args.joinToString(" ")
        if (joined == "make me a sandwich") {
            c.out.say("Okay.")
            return 0
        }
        if (c.args[0] == "rm" && c.args.any { it.startsWith("-") && it.contains('r') } && c.args.contains("/")) {
            return cRm(Ctx(c.args.drop(1), c.stdin, c.out))
        }
        c.out.fail("$USER is not in the sudoers file.  This incident will be reported.")
        return 1
    }

    private fun cPing(c: Ctx): Int {
        val target = c.args.firstOrNull { !it.startsWith("-") }
        if (target == null) {
            c.out.fail("usage: ping <host>")
            return 2
        }
        c.out.say("(simulated: this terminal does not use the network)", TermColor.Dim)
        c.out.say("PING $target (127.0.0.1) 56(84) bytes of data.")
        val times = ArrayList<Double>()
        for (i in 1..4) {
            c.out.pause(420)
            val t = 0.02 + random.nextDouble() * 0.06
            times += t
            c.out.say(String.format(Locale.US, "64 bytes from $target (127.0.0.1): icmp_seq=%d ttl=64 time=%.3f ms", i, t))
        }
        c.out.say("")
        c.out.say("--- $target ping statistics ---")
        c.out.say("4 packets transmitted, 4 received, 0% packet loss")
        c.out.say(String.format(Locale.US, "rtt min/avg/max = %.3f/%.3f/%.3f ms", times.min(), times.average(), times.max()))
        return 0
    }

    // ------------------------------------------------------------------ perintah: seru-seruan

    private fun cCowsay(c: Ctx): Int {
        val raw = if (c.args.isNotEmpty()) listOf(c.args.joinToString(" ")) else c.stdin ?: emptyList()
        val words = raw.joinToString(" ").split(Regex("\\s+")).filter { it.isNotEmpty() }
        val msg = ArrayList<String>()
        var cur = ""
        for (w in words) {
            if (cur.isEmpty()) {
                cur = w
            } else if (cur.length + 1 + w.length <= 30) {
                cur += " $w"
            } else {
                msg += cur
                cur = w
            }
        }
        if (cur.isNotEmpty()) msg += cur
        if (msg.isEmpty()) msg += "Moo."
        val width = msg.maxOf { it.length }
        c.out.say(" " + "_".repeat(width + 2))
        if (msg.size == 1) {
            c.out.say("< " + msg[0] + " >")
        } else {
            msg.forEachIndexed { i, l ->
                val (a, b) = when (i) {
                    0 -> "/" to "\\"
                    msg.lastIndex -> "\\" to "/"
                    else -> "|" to "|"
                }
                c.out.say("$a " + l.padEnd(width) + " $b")
            }
        }
        c.out.say(" " + "-".repeat(width + 2))
        c.out.say("        \\   ^__^")
        c.out.say("         \\  (oo)\\_______")
        c.out.say("            (__)\\       )\\/\\")
        c.out.say("                ||----w |")
        c.out.say("                ||     ||")
        return 0
    }

    private fun cLolcat(c: Ctx): Int {
        val lines = if (c.args.isNotEmpty()) listOf(c.args.joinToString(" ")) else c.stdin ?: emptyList()
        var k = random.nextInt(RAINBOW.size)
        for (l in lines) {
            val spans = ArrayList<TermSpan>()
            for (ch in l) {
                spans += TermSpan(ch.toString(), RAINBOW[k % RAINBOW.size], true)
                if (!ch.isWhitespace()) k++
            }
            k++
            c.out.line(TermLine(spans))
        }
        return 0
    }

    private fun cSl(c: Ctx): Int {
        val train = listOf(
            "     ____            ",
            "  __|    |___________ ",
            " |  []  []  []  []  |=",
            " '-O--------------O-' "
        )
        val width = 38
        var x = -train[0].length
        while (x < width) {
            val lines = train.map { row ->
                val sb = StringBuilder()
                for (col in 0 until width) {
                    val idx = col - x
                    sb.append(if (idx in row.indices) row[idx] else ' ')
                }
                TermLine.of(sb.toString().trimEnd(), TermColor.Yellow, true)
            }
            c.out.steps += TermStep.Frame(lines)
            c.out.pause(70)
            x += 2
        }
        c.out.steps += TermStep.Frame(emptyList())
        c.out.say("Choo choo.", TermColor.Dim)
        return 0
    }

    private fun cMatrix(c: Ctx): Int {
        val cols = 34
        val rows = 10
        val glyphs = "01abcdefXYZ$#@%&*+=<>?"
        val heads = IntArray(cols) { -random.nextInt(rows * 2) }
        val trails = IntArray(cols) { 3 + random.nextInt(5) }
        repeat(22) {
            val lines = ArrayList<TermLine>()
            for (r in 0 until rows) {
                val spans = ArrayList<TermSpan>()
                val buf = StringBuilder()
                var curColor: TermColor? = null
                for (col in 0 until cols) {
                    val d = heads[col] - r
                    val (ch, color) = when {
                        d == 0 -> glyphs[random.nextInt(glyphs.length)] to TermColor.White
                        d in 1..trails[col] -> glyphs[random.nextInt(glyphs.length)] to TermColor.Green
                        else -> ' ' to TermColor.Green
                    }
                    if (curColor != null && curColor != color) {
                        spans += TermSpan(buf.toString(), curColor, true)
                        buf.setLength(0)
                    }
                    curColor = color
                    buf.append(ch)
                }
                if (buf.isNotEmpty() && curColor != null) spans += TermSpan(buf.toString(), curColor, true)
                lines += TermLine(spans)
            }
            c.out.steps += TermStep.Frame(lines)
            c.out.pause(90)
            for (col in 0 until cols) {
                heads[col]++
                if (heads[col] - trails[col] > rows) {
                    heads[col] = -random.nextInt(rows)
                    trails[col] = 3 + random.nextInt(5)
                }
            }
        }
        c.out.steps += TermStep.Frame(emptyList())
        c.out.say("Wake up, Steve...", TermColor.Green)
        return 0
    }

    private fun cHack(c: Ctx): Int {
        val o = c.out
        o.say("Initiating hack sequence on target 'mojang-mainframe'...", TermColor.Green)
        o.pause(400)
        val stages = listOf(
            "Bypassing firewall",
            "Reticulating splines",
            "Decrypting the enchanting table",
            "Convincing the creeper to cooperate"
        )
        for (st in stages) {
            o.say(st + "...", TermColor.Dim)
            o.line(TermLine.of(bar(0, 24), TermColor.Green))
            var pct = 0
            while (pct < 100) {
                pct = (pct + 10 + random.nextInt(25)).coerceAtMost(100)
                o.steps += TermStep.Replace(TermLine.of(bar(pct, 24), TermColor.Green))
                o.pause(110)
            }
        }
        o.pause(300)
        o.say("")
        o.spans(TermSpan("ACCESS GRANTED", TermColor.Green, true))
        o.pause(600)
        o.say("...just kidding. This is a toy and nothing was hacked. Go play Minecraft.", TermColor.Dim)
        return 0
    }

    private fun fakeWipe(o: Out) {
        o.say("rm: removing everything (just kidding, watch)...", TermColor.Red)
        for (d in listOf("/bin", "/usr", "/etc", "/home/amber/Documents", "/home/amber/Downloads", "/proc", "/dev", "/")) {
            o.pause(260)
            o.say("removed '$d'", TermColor.Red)
        }
        o.pause(700)
        o.say("")
        o.say("Just kidding. This terminal is a simulation: nothing was deleted.", TermColor.Yellow, true)
    }

    private fun cCreeper(c: Ctx): Int {
        val o = c.out
        o.say("   +--------+", TermColor.Green)
        o.say("   |##    ##|", TermColor.Green)
        o.say("   |##    ##|", TermColor.Green)
        o.say("   |   ##   |", TermColor.Green)
        o.say("   | ###### |", TermColor.Green)
        o.say("   | ##  ## |", TermColor.Green)
        o.say("   +--------+", TermColor.Green)
        o.pause(600)
        o.say("Ssssss...", TermColor.Green)
        o.pause(700)
        o.say("Sssssssss...", TermColor.Green, true)
        o.pause(900)
        o.say("*** BOOM ***", TermColor.Orange, true)
        o.pause(400)
        o.say("amber was blown up by Creeper", TermColor.Dim)
        return 0
    }

    private fun cHerobrine(c: Ctx): Int {
        c.out.say("Herobrine joined the game", TermColor.Yellow)
        c.out.pause(1200)
        c.out.say("Herobrine left the game", TermColor.Yellow)
        c.out.pause(500)
        c.out.say("(He was never here.)", TermColor.Dim)
        return 0
    }

    private fun cKonami(c: Ctx): Int {
        c.out.say("UP UP DOWN DOWN LEFT RIGHT LEFT RIGHT B A", TermColor.Cyan, true)
        c.out.pause(400)
        c.out.say("+30 lives. Cheat mode: enabled. (Not really.)", TermColor.Yellow)
        return 0
    }

    private fun cVim(c: Ctx): Int {
        repeat(8) { c.out.say("~", TermColor.Blue) }
        c.out.say("")
        c.out.say("You are now stuck in vim. To leave, type :q  (or :q! if you mean it)", TermColor.Yellow)
        return 0
    }

    private fun rickroll(o: Out) {
        o.say("Downloading free-diamonds.exe ...", TermColor.Dim)
        o.line(TermLine.of(bar(0, 24), TermColor.Green))
        var pct = 0
        while (pct < 100) {
            pct = (pct + 12 + random.nextInt(20)).coerceAtMost(100)
            o.steps += TermStep.Replace(TermLine.of(bar(pct, 24), TermColor.Green))
            o.pause(120)
        }
        o.say("Installing free diamonds...", TermColor.Dim)
        o.pause(500)
        o.say("Unlocking OP...", TermColor.Dim)
        o.pause(500)
        o.say("")
        o.spans(TermSpan("Gotcha.", TermColor.Accent, true))
        o.pause(500)
        o.steps += TermStep.OpenUrl(RICK_URL)
    }

    // ------------------------------------------------------------------ perintah Minecraft (diawali /)

    private fun minecraftCommand(line: String, o: Out) {
        val t = line.trim().split(Regex("\\s+"))
        val cmd = t[0].removePrefix("/")
        when (cmd) {
            "give" -> {
                val item = t.getOrNull(2)?.removePrefix("minecraft:")
                if (t.size < 3 || item == null) {
                    o.fail("Unknown or incomplete command. Usage: /give @s <item> [count]")
                    return
                }
                val n = t.getOrNull(3)?.toIntOrNull() ?: 1
                if (n < 1) {
                    o.fail("Integer must not be less than 1, found $n")
                    return
                }
                o.say("Gave $n [${title(item)}] to $USER")
            }
            "gamemode" -> {
                val m = t.getOrNull(1)
                val name = when (m) {
                    "survival", "s", "0" -> "Survival Mode"
                    "creative", "c", "1" -> "Creative Mode"
                    "adventure", "a", "2" -> "Adventure Mode"
                    "spectator", "sp", "3" -> "Spectator Mode"
                    else -> null
                }
                if (name == null) o.fail("Unknown or incomplete command. Usage: /gamemode <survival|creative|adventure|spectator>")
                else o.say("Set own game mode to $name")
            }
            "time" -> {
                val v = t.getOrNull(2)
                val ticks = when (v) {
                    "day" -> 1000
                    "noon" -> 6000
                    "night" -> 13000
                    "midnight" -> 18000
                    else -> v?.toIntOrNull()
                }
                if (t.getOrNull(1) != "set" || ticks == null) o.fail("Unknown or incomplete command. Usage: /time set <day|noon|night|midnight|ticks>")
                else o.say("Set the time to $ticks")
            }
            "weather" -> {
                val w = t.getOrNull(1)
                when (w) {
                    "clear" -> o.say("Set the weather to clear")
                    "rain" -> o.say("Set the weather to rain")
                    "thunder" -> o.say("Set the weather to rain and thunder")
                    else -> o.fail("Unknown or incomplete command. Usage: /weather <clear|rain|thunder>")
                }
            }
            "seed" -> o.say("Seed: [${random.nextLong()}]")
            "say" -> o.say("[$USER] " + t.drop(1).joinToString(" "))
            "tp" -> o.say("Teleported $USER to 0.50, 64.00, 0.50")
            "kill" -> {
                o.say("Killed $USER")
                o.pause(500)
                o.say("You died! Respawning...", TermColor.Red)
            }
            "op" -> o.say("Made ${t.getOrNull(1) ?: USER} a server operator (not really)")
            else -> o.fail("Unknown or incomplete command, see below for error\n${t[0]}<--[HERE]")
        }
    }
}

/** Kalkulator rekursif kecil: + - * / % ^ tanda kurung, sqrt(), pi, e. */
private class Calc(private val s: String) {
    private var i = 0

    fun eval(): Double {
        val v = expr()
        skip()
        if (i < s.length) throw IllegalArgumentException("unexpected '${s[i]}'")
        return v
    }

    private fun skip() {
        while (i < s.length && s[i] == ' ') i++
    }

    private fun expr(): Double {
        var v = term()
        while (true) {
            skip()
            if (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]
                val r = term()
                v = if (op == '+') v + r else v - r
            } else {
                return v
            }
        }
    }

    private fun term(): Double {
        var v = pow()
        while (true) {
            skip()
            if (i < s.length && (s[i] == '*' || s[i] == '/' || s[i] == '%')) {
                val op = s[i++]
                val r = pow()
                v = when (op) {
                    '*' -> v * r
                    '/' -> {
                        if (r == 0.0) throw ArithmeticException("division by zero")
                        v / r
                    }
                    else -> {
                        if (r == 0.0) throw ArithmeticException("division by zero")
                        v % r
                    }
                }
            } else {
                return v
            }
        }
    }

    private fun pow(): Double {
        val b = unary()
        skip()
        if (i < s.length && s[i] == '^') {
            i++
            return Math.pow(b, pow())
        }
        return b
    }

    private fun unary(): Double {
        skip()
        if (i < s.length && s[i] == '-') {
            i++
            return -unary()
        }
        if (i < s.length && s[i] == '+') {
            i++
            return unary()
        }
        return primary()
    }

    private fun primary(): Double {
        skip()
        if (i >= s.length) throw IllegalArgumentException("unexpected end")
        val c = s[i]
        if (c == '(') {
            i++
            val v = expr()
            skip()
            if (i >= s.length || s[i] != ')') throw IllegalArgumentException("missing ')'")
            i++
            return v
        }
        if (c.isDigit() || c == '.') {
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return s.substring(st, i).toDoubleOrNull() ?: throw IllegalArgumentException("bad number")
        }
        if (c.isLetter()) {
            val st = i
            while (i < s.length && s[i].isLetter()) i++
            return when (val name = s.substring(st, i)) {
                "pi" -> Math.PI
                "e" -> Math.E
                "sqrt" -> {
                    skip()
                    if (i >= s.length || s[i] != '(') throw IllegalArgumentException("sqrt needs (...)")
                    i++
                    val v = expr()
                    skip()
                    if (i >= s.length || s[i] != ')') throw IllegalArgumentException("missing ')'")
                    i++
                    if (v < 0) throw ArithmeticException("sqrt of a negative number")
                    Math.sqrt(v)
                }
                else -> throw IllegalArgumentException("unknown '$name'")
            }
        }
        throw IllegalArgumentException("unexpected '$c'")
    }
}
