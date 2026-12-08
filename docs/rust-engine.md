# Mesin Rust di AmberLauncher

Pilihan **Rust** di Buat Instance menjalankan Minecraft Java 26.3 yang ditulis ulang dalam Rust. Tidak ada JVM, `client.jar`, atau mod Fabric/Forge. Instance lama dari slot "Horizon" dijalankan mesin ini juga.

Sumbernya fork [starling-extras](https://github.com/CihuyAkz/starling-extras) (MIT, turunan Horizon/Starling) pada commit yang dipatok, ditambah perubahan Amber. Nama "Starling" hanya ada di dalam kode (id loader, folder data, nama kelas), tidak ditampilkan di aplikasi. Berkas lisensi asli tetap ikut di APK.

Status: **belum diuji di perangkat.**

## Di HP

- Android 9 ke atas, arm64. APK 32-bit tidak membawa mesin ini.
- Akun offline dan Microsoft diambil dari launcher. PLAY menulis `accounts/accounts.json` dan `horizon-args.txt` di `files/starling`.
- World: format sama dengan world Java (`level.dat` dan folder `region` berisi berkas `.mca`; mesin memperbarui world 1.8 sampai 26.2 seperti Minecraft asli). Tab World di layar Mod memasang, mendaftar, mengekspor (zip), dan menghapus world di `saves` folder game mesin (`HorizonContent.gameHome`), lewat `WorldInstaller` yang sama dengan instance Java. World buatan versi lebih baru dari 26.3, atau yang memakai blok dan mod Java, tidak bisa dibuka.
- Berkas resmi Minecraft (sekitar 500 MiB) diunduh launcher lewat UNDUH (patokan: `assets/starling-pins.json`).
- Setelah game disiapkan ke `files/starling/resources`, mesin menghapus unduhan itu (`files/starling/minecraft`). Jadi "terpasang" = penanda unduhan ada **atau** `resources/assets/minecraft/sounds.json` ada. Periksa ulang syarat ini tiap memperbarui mesin.
- Pengaturan > Rust ditulis ke `android-launcher.json` dan `horizon-graphics.txt`. "Kontrol Amber" ditulis ke `horizon-touch.json`.

## Cara membangun

Tidak ada yang perlu diurus manual: workflow Build APK menghitung tanda Release mesin (`scripts/build-horizon-engine.sh --print-tag`); bila belum ada, job mesin membangunnya, lalu Gradle (`fetchHorizonEngine`) mengambilnya. Bila gagal, APK tetap dibangun tanpa mesin Rust.

Konfigurasi ada di `horizon-engine.properties` (nama dipertahankan untuk workflow):

| Kunci | Arti |
|---|---|
| `source_repo`, `commit` | sumber yang dipatok |
| `profile` | `release` (ThinLTO) atau `fast` |
| `patch_set` | folder perubahan Amber di `third_party/horizon-patches/` |
| `revision` | naikkan untuk memaksa bangun ulang |
| `native_mods` | mod bawaan yang dikompilasi ke dalam mesin |

Mengganti `commit` berarti juga memperbarui `app/src/main/assets/starling-pins.json` dari `research-lock.json` sumbernya (build berhenti bila beda), dan membuat ulang patch yang tidak lagi cocok.

### Mod bawaan

Disisipkan ke salinan sumber oleh `scripts/amber-mixins.py` (pengganti horizon-mixins, yang repositorinya tidak bisa diunduh lagi), lalu dikompilasi ke dalam pustaka mesin, jadi tidak bisa ditambah saat aplikasi berjalan. Yang didukung: jenis `HEAD` (juga `cancellable`), `RETURN`, `MODIFY_ARG`, `[[crate]]`, dan folder `data/`; selain itu build menolak mod tersebut. Setelah mengubah skrip itu, naikkan `revision`. Bila gagal, mod yang disebut di galat dibuang lalu dicoba lagi; bila tetap gagal, mesin terbit tanpa mod. Yang berhasil dicatat di `assets/native-mods/compiled.txt`. Mod mati sampai dinyalakan.

### Kalau build gagal

- Mod gagal: unduh `mod-log.txt` dari Release mesin (`rust-engine-...`).
- Mesin gagal total: unduh `engine-error.txt` dari Release `rust-engine-log`.

## Perubahan Amber (`amber7`)

| Patch | Isi |
|---|---|
| 0001 | kelas Java: R dan Discord Rich Presence milik Amber, data di `files/starling` |
| 0002 | pemberitahuan pembaruan bawaan mati |
| 0003 | Compile mod native lewat server pihak ketiga mati |
| 0004 | Rekam performa dari launcher |
| 0005 (dua berkas) | Kontrol Amber; patuh pada pilihan launcher |
| 0006 | penantian untuk mod native |
| 0007 | sidebar Amber |
| 0008, 0009 | Fibrus Pad (mati kecuali env `FIBRUS_PAD`) |
| 0010 | mulai lebih ringan |
| 0011 | buka batas FPS (opsional, env `FIBRUS_UNLOCK_FPS`) |
| 0012 | dok editor kontrol, makro, Keluar dari game menyimpan dunia |
| 0013 | nama yang tampil: Rust |
| 0014 | batu asah tidak lagi membuat server internal crash |
| 0015 | server internal yang crash menyimpan dunia dan pemain dulu |
| 0016 | sidebar dalam bahasa Amber: kamus (`AMBER_SIDEBAR_TEXT`) dan font cadangan (`AMBER_FONTS`) |
| 0017 | "Edit tombol" membuka editor kontrol Amber di atas game (`AMBER_EDITOR`) |
| 0018 | Freecam+ jalan di layar sentuh; tombol kustom tidak lagi terkirim dua kali ke mod |
| 0019 | game tidak dijeda (dan tombol mesin tidak ikut tampil) saat editor kontrol Amber memegang fokus |
| 0020 | melengkapi 0018: berkas hook gerak Freecam+ yang tertinggal, tanpanya mod ini gagal dikompilasi dan dibuang dari mesin |

Patch 0008 sampai 0011 berasal dari [Fibrus-Launcher](https://github.com/ItsVynzzzz/Fibrus-Launcher).

### Kontrol Amber: editor, nilai, dan bahasa sidebar

Hanya berlaku bila "Kontrol Amber" menyala (Pengaturan > Rust). Dengan kontrol bawaan mesin tidak ada yang berubah: sidebar tidak ada dan "Edit tombol" memakai editor mesin.

- **Editor.** Tombol "Edit tombol" di sidebar menaikkan bit `EDIT` di keadaan layar (`amber_input.rs`, dibaca `GameActivity.nativeAmberState`). `StarlingOverlay.attachEditor` melihat bit itu, membuka `CustomGuiEditorScreen(isIngame = true)` di jendela terpisah di atas game, dan mengabari mesin (`nativeAmberEditOpened`). Selama terbuka, mesin tidak menggambar tombolnya dan mengabaikan sentuhan. Saat editor ditutup, launcher menulis tata letak yang tersimpan (preset instance, atau layout global) ke `horizon-touch.json` lewat `RustTouchLayout.sync` lalu memanggil `nativeAmberEditClosed`; mesin membaca berkas itu lagi tanpa keluar dari game. Bila editor Amber tidak tampil dalam ±3 detik, mesin membuka editornya sendiri. Jendela editor mengambil fokus (untuk papan ketik), yang bagi mesin berarti game kehilangan fokus: selama editor terbuka mesin tidak menjeda game (`amber_input::editing`, patch 0019). Layout global selalu dibaca ulang dari berkas saat PLAY (`RustTouchLayout`), karena editor di proses `:rust` menyimpannya tanpa memberi tahu proses launcher.
- **Nilai.** Sensitivitas kamera, ukuran tombol, balik sumbu Y, mode kidal, lompat otomatis, getar, resolusi 3D, dan animasi game disimpan di Amber (`LauncherSettings.rust*`, `RustSettings`) dan disamakan dua arah dengan `horizon-touch.json` oleh `RustControlSync`: dua pihak dibandingkan dengan catatan `amber-controls-applied.json` (nilai terakhir yang disamakan); yang berubah sejak catatan menang, dan bila Amber dan mesin sama-sama berubah, Amber menang. Disamakan saat PLAY (Amber -> mesin), saat kembali ke launcher dan saat tab Rust dibuka (mesin -> Amber). Mesin yang sedang berjalan hanya membaca berkas ini saat dibuka dan setelah editor ditutup, jadi nilai yang diubah di Amber berlaku di PLAY berikutnya.
- **Bahasa sidebar.** Mesin tidak punya kamus. Saat PLAY `RustSidebarText` menulis `amber-sidebar-text.tsv` (`Indonesia<TAB>terjemahan`, hanya yang berbeda) dari berkas terjemahan Amber dan `RustSidebarText.fontSpec` menunjuk font sistem untuk huruf yang tidak ada di font mesin (Thai, Mandarin, tanda baca Vietnam). Kata baru di sidebar: tambahkan ke `RustSidebarText.KEYS`, ke `android_amber_sidebar.rs`, dan ke `assets/lang/<bahasa>/rust-kontrol.tsv`.

## Memeriksa di komputer

```bash
scripts/build-horizon-engine.sh --print-tag      # tanda Release untuk konfigurasi sekarang
scripts/fetch-horizon-engine.sh                  # pasang mesin dari Release
scripts/fetch-horizon-engine.sh --remove         # lepas lagi
```

## Mod komunitas dan Amber Lyrics (`community-mods/`)

Tiap `community-mods/*.hnmod` (bundel mixin: `horizon-native.json` + `mixins/<id>/`) dikompilasi ke dalam mesin oleh
build mesin, seperti 15 modul bawaan: `scripts/community-mods.py unpack` memeriksa dan membuka bundel (menolak
build.rs, proc-macro, `include!`, `env!`, `#[path]`, dan dependensi git atau path), `amber-mixins.py` menyisipkannya, dan
`register` menaruh id-nya di `ANDROID_BUNDLED` supaya mati sampai dihidupkan. Isi folder ini ikut dalam tanda Release
mesin (akhiran `-c<hash>`): menambah atau mengubah berkasnya = mesin dibangun ulang. Mod yang gagal dikompilasi dibuang
dan alasannya ditulis di `mod-log.txt`; daftar Mod di HP hanya menampilkan mod yang benar-benar terkompilasi
(`assets/native-mods/compiled.txt`).

Isi sekarang: Amber Lyrics (`docs/amber-lyrics.md`), Litematica, dan Voice Chat. Voice Chat butuh `RECORD_AUDIO`: mesin
bawaan hanya menanyakannya untuk build dari server pembangun, jadi Amber menanyakannya saat modnya dinyalakan di layar Mod.
