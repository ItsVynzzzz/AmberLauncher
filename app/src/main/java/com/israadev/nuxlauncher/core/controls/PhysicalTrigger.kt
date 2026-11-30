package com.israadev.nuxlauncher.core.controls

import com.movtery.inputmap.keycodes.LwjglGlfwKeycode

/**
 * Pemicu makro dari mouse atau keyboard fisik, disimpan sebagai satu Int di [PhysicalMacro.trigger]:
 *  - 0            = tidak ada pemicu.
 *  - bilangan > 0 = kode tombol keyboard GLFW.
 *  - bilangan < 0 = tombol mouse GLFW, dikodekan -(tombol + 1): kiri = -1, kanan = -2, tengah = -3.
 *
 * Hanya klik kiri, kanan, dan tengah yang didukung, sama dengan tombol mouse yang diteruskan launcher
 * ke game (tombol samping mouse tidak dibaca launcher).
 */
object PhysicalTrigger {
    const val NONE = 0

    private const val MOUSE_COUNT = 3
    private const val MAX_KEY = LwjglGlfwKeycode.GLFW_KEY_LAST

    fun mouse(glfwButton: Int): Int = -(glfwButton + 1)

    fun isMouse(code: Int): Boolean = code < 0

    /** Nomor tombol mouse GLFW dari [code] (hanya berarti bila [isMouse]). */
    fun mouseButton(code: Int): Int = -code - 1

    /** Kode dari berkas atau pemilih yang tak dikenal diperlakukan sebagai "tidak ada". */
    fun sanitize(code: Int): Int = when {
        code in 1..MAX_KEY && code != LwjglGlfwKeycode.GLFW_KEY_ESCAPE -> code
        code < 0 && mouseButton(code) < MOUSE_COUNT -> code
        else -> NONE
    }

    /**
     * Pemicu dari pilihan di pemilih tombol, atau [NONE] bila pilihan itu tidak bisa jadi pemicu
     * (gulir, tombol samping mouse, dan Escape: Escape tetap harus bisa dipakai untuk menjeda game).
     */
    fun fromPick(option: KeyOption): Int = when {
        option.isScroll -> NONE
        option.isMouseButton -> sanitize(mouse(option.mouseButton))
        else -> sanitize(option.keyCode)
    }

    /** Pilihan di pemilih tombol yang sama dengan pemicu [code] (untuk menandai pilihan sekarang). */
    fun matches(option: KeyOption, code: Int): Boolean = code != NONE && fromPick(option) == code

    /** Nama untuk ditampilkan; null bila tidak ada pemicu. */
    fun nameOf(code: Int): String? = when {
        code == NONE -> null
        isMouse(code) -> when (mouseButton(code)) {
            LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT -> "Klik kiri mouse"
            LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT -> "Klik kanan mouse"
            LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_MIDDLE -> "Klik tengah mouse"
            else -> null
        }
        else -> KeycodeCatalog.getKeyName(code)
    }
}
