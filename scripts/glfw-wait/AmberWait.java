package org.lwjgl.glfw;

import java.util.concurrent.locks.LockSupport;

/**
 * Jeda untuk glfwWaitEvents/glfwWaitEventsTimeout di Android.
 *
 * Di stub GLFW Android kedua fungsi itu kosong. Pembatas FPS Minecraft memanggil glfwWaitEventsTimeout
 * berulang sampai waktu frame berikutnya, jadi dengan stub kosong thread render berputar 100% CPU di menu,
 * layar muat, mode AFK, dan setiap kali batas FPS dipakai. HP jadi panas lalu prosesornya diturunkan Android.
 * Di sini thread benar-benar tidur; 1 ms terakhir tetap dipintal supaya batas FPS tidak meleset.
 *
 * Dipasang ke jar LWJGL oleh scripts/glfw-wait/PatchGlfwWait.java.
 */
public final class AmberWait {
    private static final long SPIN_NANOS = 1_000_000L;
    private static final long MAX_SLEEP_NANOS = 100_000_000L;

    private AmberWait() {
    }

    public static void waitSeconds(double seconds) {
        if (!(seconds > 0.0)) {
            return; // 0, negatif, atau NaN
        }
        long nanos = seconds >= 0.1 ? MAX_SLEEP_NANOS : (long) (seconds * 1.0e9);
        if (nanos > SPIN_NANOS) {
            LockSupport.parkNanos(nanos - SPIN_NANOS);
        }
    }

    public static void idle() {
        LockSupport.parkNanos(1_000_000L);
    }
}
