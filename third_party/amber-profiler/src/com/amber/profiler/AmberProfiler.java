package com.amber.profiler;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.management.CompilationMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pencatat profil thread render Minecraft (java agent). Hanya membaca: tidak mengubah kelas game apa pun.
 *
 * Tiap 50 ms tumpukan panggilan thread render dicuplik, lalu tiap 30 detik ringkasannya ditulis ke log:
 * ke mana waktu frame habis (kode Java game/mod, panggilan grafis, menunggu GPU) dan fungsi mana yang
 * paling berat. Nama kelas game di Fabric berbentuk class_1234.method_5678 (nama intermediary); itu cukup
 * untuk diterjemahkan ke nama asli lewat pemetaan Yarn.
 */
public final class AmberProfiler implements Runnable {
    private static final long REPORT_MS = Long.getLong("amber.profiler.reportMs", 30_000L);
    private static final int TOP_SELF = 8;
    private static final int TOP_TOTAL = 14;

    private static final String JAVA_CODE = "kode Java game/mod";
    private static final String GL_CALL = "panggilan grafis (renderer+driver)";
    private static final String SWAP = "kirim frame/tunggu GPU";
    private static final String LIMITER = "jeda batas FPS";
    private static final String WAITING = "menunggu lain";
    private static final String[] CATEGORIES = {JAVA_CODE, GL_CALL, SWAP, LIMITER, WAITING};

    private final Map<String, int[]> categories = new HashMap<>();
    private final Map<String, int[]> self = new HashMap<>();
    private final Map<String, int[]> total = new HashMap<>();
    private final Set<String> seen = new HashSet<>();
    private int samples;
    private final Map<Long, Long> threadCpu = new HashMap<>();
    private long jitMillis;

    public static void premain(String args) {
        try {
            Thread t = new Thread(new AmberProfiler(), "Amber-Profiler");
            t.setDaemon(true);
            t.start();
        } catch (Throwable ignored) {
            // Profil hanya tambahan: kegagalannya tidak boleh mengganggu game.
        }
    }

    @Override
    public void run() {
        try {
            PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8");
            // Java 8 menghentikan semua thread tiap cuplikan, jadi di sana dicuplik lebih jarang.
            long interval = System.getProperty("java.specification.version", "1.8").startsWith("1.") ? 100L : 50L;
            Thread render = null;
            long windowStart = 0L;
            while (true) {
                Thread.sleep(interval);
                if (render == null || !render.isAlive()) {
                    render = findRenderThread();
                    if (render == null) continue;
                    reset();
                    windowStart = System.currentTimeMillis();
                    threads(null, 1L);
                }
                StackTraceElement[] stack = render.getStackTrace();
                if (stack.length > 0) record(stack, render.getState());
                if (System.currentTimeMillis() - windowStart >= REPORT_MS) {
                    long wall = System.currentTimeMillis() - windowStart;
                    report(out, wall / 1000L);
                    threads(out, wall);
                    reset();
                    windowStart = System.currentTimeMillis();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Thread game paling boros CPU selama jendela terakhir beserta yang sedang dikerjakannya, dan lama kompilasi
     * JIT. Dengan out == null hanya mencatat titik awal. Kegagalan di sini tidak menghentikan cuplikan utama.
     */
    private void threads(PrintStream out, long wallMillis) {
        try {
            ThreadMXBean mx = ManagementFactory.getThreadMXBean();
            Map<Long, Long> now = new HashMap<>();
            List<long[]> used = new ArrayList<>();
            for (long id : mx.getAllThreadIds()) {
                long cpu = mx.getThreadCpuTime(id);
                if (cpu < 0L) continue;
                now.put(id, cpu);
                Long before = threadCpu.get(id);
                long delta = cpu - (before == null ? 0L : before);
                used.add(new long[] {id, delta / 10_000L / Math.max(1L, wallMillis)});
            }
            threadCpu.clear();
            threadCpu.putAll(now);

            CompilationMXBean jit = ManagementFactory.getCompilationMXBean();
            long compiled = jit != null && jit.isCompilationTimeMonitoringSupported() ? jit.getTotalCompilationTime() : 0L;
            long spent = compiled - jitMillis;
            jitMillis = compiled;
            if (out == null) return;

            Collections.sort(used, new Comparator<long[]>() {
                @Override
                public int compare(long[] a, long[] b) {
                    return Long.compare(b[1], a[1]);
                }
            });
            StringBuilder sb = new StringBuilder("\u25B7 [Profil] thread game tersibuk:");
            int shown = 0;
            for (long[] entry : used) {
                if (shown == 4 || entry[1] < 5L) break;
                ThreadInfo info = mx.getThreadInfo(entry[0], 4);
                if (info == null) continue;
                sb.append(shown++ == 0 ? " " : ", ").append(info.getThreadName()).append(' ').append(entry[1]).append('%');
                StackTraceElement[] stack = info.getStackTrace();
                if (stack.length > 0 && !"Render thread".equals(info.getThreadName())) {
                    sb.append(" (").append(label(stack[0]));
                    for (int i = 1; i < stack.length; i++) sb.append(" < ").append(label(stack[i]));
                    sb.append(')');
                }
            }
            if (spent > 0L) sb.append(" | kompilasi JIT ").append(spent / 1000L).append(" dtk");
            out.println(sb);
        } catch (Throwable ignored) {
        }
    }

    private static Thread findRenderThread() {
        ThreadGroup group = Thread.currentThread().getThreadGroup();
        while (group.getParent() != null) group = group.getParent();
        Thread[] list = new Thread[group.activeCount() * 2 + 32];
        int n = group.enumerate(list, true);
        for (int i = 0; i < n; i++) {
            String name = list[i].getName();
            if ("Render thread".equals(name) || "Client thread".equals(name)) return list[i];
        }
        return null;
    }

    private void reset() {
        categories.clear();
        self.clear();
        total.clear();
        samples = 0;
    }

    private void record(StackTraceElement[] stack, Thread.State state) {
        samples++;
        add(categories, category(stack, state));

        StackTraceElement top = stack[0];
        String key = label(top);
        // Untuk fungsi native/JDK, pemanggilnya yang menjelaskan untuk apa waktu itu dipakai.
        if (stack.length > 1 && isLibrary(top.getClassName())) key = key + " < " + label(stack[1]);
        add(self, key);

        seen.clear();
        for (StackTraceElement frame : stack) {
            if (isLibrary(frame.getClassName())) continue;
            String name = label(frame);
            if (seen.add(name)) add(total, name);
        }
    }

    private static String category(StackTraceElement[] stack, Thread.State state) {
        for (StackTraceElement frame : stack) {
            String method = frame.getMethodName();
            if (frame.getClassName().equals("org.lwjgl.glfw.AmberWait")) return LIMITER;
            if (method.equals("glfwSwapBuffers") || method.contains("eglSwapBuffers")) return SWAP;
            if (method.contains("ClientWaitSync") || method.equals("glFinish") || method.equals("nglFinish")) return SWAP;
        }
        String top = stack[0].getClassName();
        if (top.startsWith("org.lwjgl.opengl") || top.startsWith("org.lwjgl.system.JNI")) return GL_CALL;
        return state == Thread.State.RUNNABLE ? JAVA_CODE : WAITING;
    }

    /** Pustaka umum: tidak dihitung sebagai "bagian game" di daftar terberat. */
    private static boolean isLibrary(String cls) {
        return cls.startsWith("java.") || cls.startsWith("jdk.") || cls.startsWith("sun.")
            || cls.startsWith("org.lwjgl.") || cls.startsWith("it.unimi.") || cls.startsWith("com.google.")
            || cls.startsWith("org.apache.") || cls.startsWith("org.joml.");
    }

    private static String label(StackTraceElement frame) {
        String cls = frame.getClassName();
        int lambda = cls.indexOf("$$Lambda");
        if (lambda > 0) cls = cls.substring(0, lambda);
        String shortName;
        int dot = cls.lastIndexOf('.');
        String simple = cls.substring(dot + 1);
        if (simple.startsWith("class_") || cls.startsWith("net.minecraft.") || cls.startsWith("com.mojang.")) {
            shortName = simple;
        } else if (cls.startsWith("net.caffeinemc.")) {
            shortName = "sodium:" + simple;
        } else {
            int prev = dot > 0 ? cls.lastIndexOf('.', dot - 1) : -1;
            shortName = cls.substring(prev + 1);
        }
        return shortName + "." + frame.getMethodName();
    }

    private static void add(Map<String, int[]> map, String key) {
        int[] count = map.get(key);
        if (count == null) map.put(key, new int[] {1});
        else count[0]++;
    }

    private void report(PrintStream out, long seconds) {
        if (samples == 0) return;
        StringBuilder head = new StringBuilder("\u25B7 [Profil] ").append(seconds).append(" dtk, ")
            .append(samples).append(" cuplikan thread render");
        for (String c : CATEGORIES) {
            int[] count = categories.get(c);
            head.append(" | ").append(c).append(' ').append(percent(count == null ? 0 : count[0])).append('%');
        }
        out.println(head);
        out.println("\u25B7 [Profil] paling sibuk (fungsi itu sendiri): " + top(self, TOP_SELF, 101));
        // Fungsi yang ada di hampir semua cuplikan (putaran utama game) tidak memberi informasi.
        out.println("\u25B7 [Profil] bagian terberat (termasuk yang dipanggilnya): " + top(total, TOP_TOTAL, 99));
    }

    private int percent(int count) {
        return (int) Math.round(count * 100.0 / samples);
    }

    private String top(Map<String, int[]> map, int limit, int belowPercent) {
        List<Map.Entry<String, int[]>> entries = new ArrayList<>(map.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, int[]>>() {
            @Override
            public int compare(Map.Entry<String, int[]> a, Map.Entry<String, int[]> b) {
                int byCount = b.getValue()[0] - a.getValue()[0];
                return byCount != 0 ? byCount : a.getKey().compareTo(b.getKey());
            }
        });
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (Map.Entry<String, int[]> e : entries) {
            int p = percent(e.getValue()[0]);
            if (p >= belowPercent) continue;
            if (shown == limit || p < 1) break;
            if (shown++ > 0) sb.append(", ");
            sb.append(e.getKey()).append(' ').append(p).append('%');
        }
        return sb.toString();
    }
}
