package com.israadev.nuxlauncher.core.controls.models

import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import java.util.UUID

/**
 * Model konfigurasi sebuah tombol virtual touch kustom
 */
data class CustomControlButton(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "BTN",
    val keyCode: Int = LwjglGlfwKeycode.GLFW_KEY_SPACE,
    val isMouseButton: Boolean = false,
    val mouseButton: Int = LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT,
    val xPercent: Float = 50f, // 0f - 100f
    val yPercent: Float = 50f, // 0f - 100f
    val widthDp: Int = 50,
    val heightDp: Int = 48,
    val opacity: Float = 0.85f, // 0f (tidak terlihat, tetap bisa disentuh) - 1.0f
    val cornerRadiusDp: Int = 8,
    // Warna sendiri (ARGB, alfa penuh) untuk badan tombol/joystick; 0 = warna bawaan (kaca gelap, garis putih,
    // kuning saat ditekan). Layout lama tanpa kolom ini memakai nilai bawaan.
    val color: Int = 0,
    val isToggle: Boolean = false,
    val isScroll: Boolean = false,
    val isSystem: Boolean = false,
    val systemAction: String = "", // "FPS", "KEYBOARD", "HIDE_GUI", "MENU" ("CLOSE" = nama lama MENU)
    val isJoystick: Boolean = false, // Virtual analog WASD joystick
    // Khusus joystick: dorong sampai tepi lingkaran = lari otomatis (Ctrl). Mati = tidak pernah lari
    // lewat joystick. Layout lama tanpa kolom ini tetap lari otomatis (nilai bawaan).
    val autoSprint: Boolean = true,
    // Macro Settings
    val isMacro: Boolean = false,
    val macroType: String = "COMMAND", // "COMMAND", "COMBO", "TURBO"
    val macroCommand: String = "",      // e.g. "/gamemode creative", "/home"
    val macroComboKey: Int = 0,        // Backward compatibility for single key
    val macroComboKeys: List<Int> = emptyList(), // Multi-key sequence executed from top to bottom
    val macroTurboIntervalMs: Long = 100L, // Auto-click speed interval in ms
    // Nama ikon gambar (jump, sneak, attack, use, inventory, chat, pause, ...); kosong = tampilkan nama sebagai teks
    val icon: String = "",
    // Kapan tombol tampil: ALWAYS = selalu, GAME = hanya saat main (kursor dikunci game),
    // MENU = hanya saat ada menu/GUI game (inventori, chat, jeda). Layout lama tanpa kolom ini = ALWAYS.
    val showMode: String = ControlShowMode.ALWAYS,
    // Makro "Urutan Aksi" (macroType = "SEQUENCE"). Layout lama tanpa kolom-kolom ini memakai nilai bawaan.
    // Tiap langkah berupa teks pendek, mis. "TAP:87", "WAIT:200", "MHOLD:1:1800" (lihat MacroScript).
    val macroSteps: List<String> = emptyList(),
    // Cara jalan: ONCE = sekali tiap ketuk, HOLD = diulang selama ditahan, TOGGLE = diulang sampai diketuk lagi.
    val macroRunMode: String = MacroRunMode.ONCE,
    // Berapa kali urutan diulang (hanya mode ONCE).
    val macroRepeat: Int = 1,
    // Jeda antar putaran (ms) untuk mode ulang.
    val macroLoopDelayMs: Int = 0,
    // Variasi acak waktu jeda/tahan, 0..50 persen (membuat tombol terasa lebih manusiawi). Juga dipakai Turbo.
    val macroJitterPercent: Int = 0,
    // Layer (lapisan tombol, dikenal dari layout Zalith 2). Kosong = tombol tidak punya layer (selalu mengikuti showMode).
    // Tombol dengan layer hanya tampil selama layernya tidak disembunyikan; layerHidden = layer ini tersembunyi saat game
    // mulai. Tombol sistem tidak pernah punya layer. Layout lama tanpa kolom-kolom ini memakai nilai bawaan.
    val layer: String = "",
    val layerHidden: Boolean = false,
    // Yang terjadi pada layer saat tombol ini disentuh: "SWITCH:nama" (buka/tutup), "SHOW:nama", "HIDE:nama" (lihat ControlLayers).
    val layerEvents: List<String> = emptyList(),
    // Tombol yang hanya mengatur layer: tidak mengirim tombol atau klik apa pun ke game.
    val layerOnly: Boolean = false,
    // Sudut mana yang dibulatkan (bit: kiri atas 1, kanan atas 2, kanan bawah 4, kiri bawah 8). Bawaan semua sudut.
    // Radius tetap dari cornerRadiusDp.
    val cornerMask: Int = ControlCorners.ALL,
    // Sentuhan tombol ini juga memutar kamera bila digeser, tanpa menunggu "Geser kamera dari tombol" di Pengaturan
    // (setara "tembus sentuhan" di Zalith 2). Hanya untuk tombol biasa (tahan = aktif).
    val lookThrough: Boolean = false,
    // Kotak teks: hanya tulisan di layar, tidak menerima sentuhan (sentuhan langsung ke game di bawahnya).
    val isLabel: Boolean = false,
    // Tombol gulir hotbar satu arah (beda dengan widget gulir isScroll yang punya dua setengah): "UP", "DOWN" (diulang
    // selama ditahan), "UP_ONCE", "DOWN_ONCE" (sekali tiap sentuh). Kosong = bukan tombol gulir satu arah.
    val scrollDirection: String = "",
    // Khusus pil menu (tombol sistem MENU): tampilannya saat UI disembunyikan lewat ikon mata. Layout lama tanpa kolom-kolom
    // ini memakai nilai bawaan (kapsul kaca redup, ikon putih, tanpa kuning). Lihat [HiddenUi].
    val hiddenLook: String = HiddenUi.GLASS,
    val hiddenTint: String = HiddenUi.WHITE,
    val hiddenOpacity: Float = HiddenUi.DEFAULT_OPACITY,
    val hiddenGear: Boolean = true,
    val hiddenSlash: Boolean = true,
    val hiddenAutoFade: Boolean = false
)

/**
 * Pilihan tampilan pil menu saat UI disembunyikan ([CustomControlButton.hiddenLook], [CustomControlButton.hiddenTint]).
 * Nilai tak dikenal diperlakukan sebagai bawaan (GLASS, WHITE).
 */
object HiddenUi {
    /** Kapsul kaca tipis seperti biasa, tapi lebih redup. */
    const val GLASS = "GLASS"

    /** Hanya ikonnya, tanpa kapsul dan garis. */
    const val PLAIN = "PLAIN"

    /** Tidak digambar sama sekali; tetap bisa disentuh. */
    const val INVISIBLE = "INVISIBLE"

    const val WHITE = "WHITE"
    const val GREY = "GREY"
    const val YELLOW = "YELLOW"

    const val MIN_OPACITY = 0.10f
    const val DEFAULT_OPACITY = 0.55f

    /** Setelah berapa lama UI disembunyikan pil mulai memudar sendiri bila "pudar sendiri" menyala (ms). */
    const val AUTO_FADE_DELAY_MS = 3000L

    /** Kepekatan pil yang sudah memudar sendiri, sebagai pengali kepekatan saat disembunyikan. */
    const val AUTO_FADE_FACTOR = 0.22f

    fun isValidLook(v: String): Boolean = v == GLASS || v == PLAIN || v == INVISIBLE
    fun isValidTint(v: String): Boolean = v == WHITE || v == GREY || v == YELLOW
}

/** Bit sudut untuk [CustomControlButton.cornerMask]. */
object ControlCorners {
    const val TOP_LEFT = 1
    const val TOP_RIGHT = 2
    const val BOTTOM_RIGHT = 4
    const val BOTTOM_LEFT = 8
    const val ALL = 15

    fun clean(mask: Int): Int = mask and ALL
}

/** Nilai [CustomControlButton.scrollDirection]. */
object ScrollDirection {
    const val UP = "UP"
    const val DOWN = "DOWN"
    const val UP_ONCE = "UP_ONCE"
    const val DOWN_ONCE = "DOWN_ONCE"

    fun isValid(v: String): Boolean = v == UP || v == DOWN || v == UP_ONCE || v == DOWN_ONCE
    fun isUp(v: String): Boolean = v == UP || v == UP_ONCE
    fun isOnce(v: String): Boolean = v == UP_ONCE || v == DOWN_ONCE
}

/** Nilai [CustomControlButton.macroRunMode]. Nilai tak dikenal diperlakukan sebagai ONCE. */
object MacroRunMode {
    const val ONCE = "ONCE"
    const val HOLD = "HOLD"
    const val TOGGLE = "TOGGLE"

    fun isValid(mode: String): Boolean = mode == ONCE || mode == HOLD || mode == TOGGLE
}

/** Nilai [CustomControlButton.showMode] dan aturan tampilnya. Nilai tak dikenal diperlakukan sebagai ALWAYS. */
object ControlShowMode {
    const val ALWAYS = "ALWAYS"
    const val GAME = "GAME"
    const val MENU = "MENU"

    /** [inMenu] = game sedang menampilkan kursor (menu, inventori, chat, layar judul). */
    fun visible(mode: String?, inMenu: Boolean): Boolean = when (mode) {
        GAME -> !inMenu
        MENU -> inMenu
        else -> true
    }

    fun isValid(mode: String): Boolean = mode == ALWAYS || mode == GAME || mode == MENU
}
