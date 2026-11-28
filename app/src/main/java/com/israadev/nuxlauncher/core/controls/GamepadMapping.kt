package com.israadev.nuxlauncher.core.controls

import com.movtery.inputmap.keycodes.LwjglGlfwKeycode as K

/**
 * Satu masukan keyboard/mouse yang bisa dihasilkan tombol controller, dikemas dalam satu Int:
 * jenis di 16 bit atas, kode di 16 bit bawah.
 */
object PadInput {
    const val KEY = 1
    const val MOUSE = 2
    const val SCROLL = 3

    const val SCROLL_UP = 1
    const val SCROLL_DOWN = 2

    fun key(glfwKey: Int): Int = (KEY shl 16) or glfwKey
    fun mouse(button: Int): Int = (MOUSE shl 16) or button
    fun scroll(direction: Int): Int = (SCROLL shl 16) or direction

    fun kind(input: Int): Int = input ushr 16
    fun code(input: Int): Int = input and 0xFFFF

    /** Bentuk simpan: "k32" (tombol keyboard), "m0" (tombol mouse), "su"/"sd" (scroll naik/turun). */
    fun encode(input: Int): String = when (kind(input)) {
        KEY -> "k${code(input)}"
        MOUSE -> "m${code(input)}"
        else -> if (code(input) == SCROLL_UP) "su" else "sd"
    }

    /** Kebalikan [encode]; null bila teksnya tidak dikenal atau kodenya di luar jangkauan. */
    fun decode(text: String): Int? {
        if (text == "su") return scroll(SCROLL_UP)
        if (text == "sd") return scroll(SCROLL_DOWN)
        if (text.length < 2) return null
        val code = text.substring(1).toIntOrNull() ?: return null
        return when {
            text[0] == 'k' && code in 1..K.GLFW_KEY_LAST -> key(code)
            text[0] == 'm' && code in 0..K.GLFW_MOUSE_BUTTON_LAST -> mouse(code)
            else -> null
        }
    }
}

/**
 * Isi tiap tombol controller: nol sampai [MAX_COMBO] masukan yang ditekan bersamaan, terpisah untuk mode
 * bermain dan mode menu. Yang disimpan di pengaturan hanya ubahan dari bawaan, berupa pasangan
 * nama tombol -> teks, misalnya "L1" -> "k68" atau "Y" -> "k340+m0" ("" = tombol tidak melakukan apa-apa).
 */
object GamepadMapping {
    const val MAX_COMBO = 3

    /** Nama tombol di berkas pengaturan, urutannya sama dengan [Pad]. Jangan diubah: dipakai membaca simpanan. */
    private val IDS = arrayOf(
        "A", "B", "X", "Y", "L1", "R1", "L2", "R2",
        "L3", "R3", "START", "SELECT", "UP", "DOWN", "LEFT", "RIGHT"
    )

    fun id(pad: Int): String = IDS[pad]

    /** Isi bawaan satu tombol. */
    fun defaultFor(pad: Int, menu: Boolean): IntArray = if (menu) menuDefault(pad) else gameDefault(pad)

    /** Isi satu tombol: ubahan pengguna bila ada dan terbaca, selain itu bawaan. */
    fun actionFor(pad: Int, menu: Boolean, overrides: Map<String, String>?): IntArray {
        val text = overrides?.get(IDS[pad]) ?: return defaultFor(pad, menu)
        return decode(text) ?: defaultFor(pad, menu)
    }

    /** Isi semua tombol untuk satu mode. */
    fun resolve(menu: Boolean, overrides: Map<String, String>?): Array<IntArray> =
        Array(Pad.COUNT) { actionFor(it, menu, overrides) }

    /** Ubahan baru setelah satu tombol diisi [action]. Bila sama dengan bawaan, entrinya dihapus. */
    fun withAction(overrides: Map<String, String>?, pad: Int, menu: Boolean, action: IntArray): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        if (overrides != null) result.putAll(overrides)
        if (action.contentEquals(defaultFor(pad, menu))) {
            result.remove(IDS[pad])
        } else {
            result[IDS[pad]] = encode(action)
        }
        return result
    }

    fun encode(action: IntArray): String = action.joinToString("+") { PadInput.encode(it) }

    fun decode(text: String): IntArray? {
        if (text.isEmpty()) return IntArray(0)
        val parts = text.split('+')
        if (parts.size > MAX_COMBO) return null
        val result = IntArray(parts.size)
        for (i in parts.indices) result[i] = PadInput.decode(parts[i]) ?: return null
        return result
    }

    private fun gameDefault(pad: Int): IntArray = when (pad) {
        Pad.A -> key(K.GLFW_KEY_SPACE)
        Pad.B -> key(K.GLFW_KEY_LEFT_SHIFT)
        Pad.X -> key(K.GLFW_KEY_F)
        Pad.Y -> key(K.GLFW_KEY_E)
        Pad.L1, Pad.LEFT -> scroll(PadInput.SCROLL_UP)
        Pad.R1, Pad.RIGHT -> scroll(PadInput.SCROLL_DOWN)
        Pad.L2 -> mouse(K.GLFW_MOUSE_BUTTON_RIGHT)
        Pad.R2 -> mouse(K.GLFW_MOUSE_BUTTON_LEFT)
        Pad.L3 -> key(K.GLFW_KEY_LEFT_CONTROL)
        Pad.R3 -> mouse(K.GLFW_MOUSE_BUTTON_MIDDLE)
        Pad.START -> key(K.GLFW_KEY_ESCAPE)
        Pad.SELECT -> key(K.GLFW_KEY_TAB)
        Pad.UP -> key(K.GLFW_KEY_F5)
        Pad.DOWN -> key(K.GLFW_KEY_Q)
        else -> IntArray(0)
    }

    private fun menuDefault(pad: Int): IntArray = when (pad) {
        Pad.A, Pad.R2 -> mouse(K.GLFW_MOUSE_BUTTON_LEFT)
        Pad.X, Pad.L2 -> mouse(K.GLFW_MOUSE_BUTTON_RIGHT)
        // Shift + klik kiri: memindahkan tumpukan item.
        Pad.Y -> intArrayOf(PadInput.key(K.GLFW_KEY_LEFT_SHIFT), PadInput.mouse(K.GLFW_MOUSE_BUTTON_LEFT))
        Pad.B, Pad.START -> key(K.GLFW_KEY_ESCAPE)
        Pad.L1 -> scroll(PadInput.SCROLL_UP)
        Pad.R1 -> scroll(PadInput.SCROLL_DOWN)
        Pad.UP -> key(K.GLFW_KEY_UP)
        Pad.DOWN -> key(K.GLFW_KEY_DOWN)
        Pad.LEFT -> key(K.GLFW_KEY_LEFT)
        Pad.RIGHT -> key(K.GLFW_KEY_RIGHT)
        else -> IntArray(0)
    }

    private fun key(code: Int) = intArrayOf(PadInput.key(code))
    private fun mouse(button: Int) = intArrayOf(PadInput.mouse(button))
    private fun scroll(direction: Int) = intArrayOf(PadInput.scroll(direction))
}
