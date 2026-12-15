# Mesin Rust di AmberLauncher

Pilihan **Rust** di Buat Instance menjalankan Minecraft Java 26.3 yang ditulis ulang dalam Rust. Tidak ada JVM, `client.jar`, atau mod Fabric/Forge. Instance lama dari slot "Horizon" dijalankan mesin ini juga.

Mesin ini adalah [Starling](https://github.com/starling-client/starling) (dulu Horizon Android; MIT, JuanLuci dan Vasysik), turunan [Horizon](https://github.com/horizon-rust/horizon) (MIT, Ludovic Marie dan kontributor). Yang dibangun adalah salinan Starling di fork [starling-extras](https://github.com/CihuyAkz/starling-extras) pada commit yang dipatok (`horizon-engine.properties`), ditambah perubahan Amber; fork itu dikreditkan atas nama CihuyAkz di README dan situs, dan Amber sudah memodifikasinya cukup banyak. Kredit tampil untuk Starling, Horizon, dan Starling Extras di README dan situs; layar kredit di dalam game menyebut Starling dan Horizon. Nama "Starling" selain itu hanya ada di dalam kode (id loader, folder data, nama kelas). Berkas lisensi asli tetap ikut di APK.

Status: **belum diuji di perangkat.**

## Di HP

- Android 9 ke atas, arm64. APK 32-bit tidak membawa mesin ini.
- Akun offline dan Microsoft diambil dari launcher. PLAY menulis `accounts/accounts.json` dan `horizon-args.txt` di `files/starling`.
- World: format sama dengan world Java (`level.dat` dan folder `region` berisi berkas `.mca`; mesin memperbarui world 1.8 sampai 26.2 seperti Minecraft asli). Tab World di layar Mod memasang, mendaftar, mengekspor (zip), dan menghapus world di `saves` folder game mesin (`HorizonContent.gameHome`), lewat `WorldInstaller` yang sama dengan instance Java. World buatan versi lebih baru dari 26.3, atau yang memakai blok dan mod Java, tidak bisa dibuka.
- Berkas resmi Minecraft (sekitar 500 MiB) diunduh launcher lewat UNDUH (patokan: `assets/starling-pins.json`).
- Setelah game disiapkan ke `files/starling/resources`, mesin menghapus unduhan itu (`files/starling/minecraft`). Jadi "terpasang" = penanda unduhan ada **atau** `resources/assets/minecraft/sounds.json` ada. Periksa ulang syarat ini tiap memperbarui mesin.
- Pengaturan > Rust ditulis ke `android-launcher.json` dan `horizon-graphics.txt`. Enam pengaturan grafis mengalir dua arah (`StarlingSettingsSync`): ke game saat PLAY, dan dari game saat tab Rust dibuka, supaya kedua sisi menampilkan nilai yang sama. Bahasa game mengikuti bahasa Amber lewat `AMBER_LANG` di `horizon-args.txt`. Arah layar, laju layar, dan menghindari poni juga dikirim lewat `horizon-args.txt` dan diterapkan `GameActivity` (patch 0022; nilai bawaan tidak ditulis). Pilihan lain di tab itu belum dibaca mesin dan belum berefek: layar penuh imersif (mesin selalu menyembunyikan bilah sistem), rasio layar, perangkat input, anggaran cache, unggah chunk cepat, dan petunjuk performa. "Kontrol Amber" ditulis ke `horizon-touch.json`.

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
| 0015 (dua berkas) | server internal yang crash menyimpan dunia dan pemain dulu; menu ala Minecraft/Fabric: Options biasa, tombol Mods (menggantikan Realms dan Report Bugs), layar Mods dua panel mirip Mod Menu |
| 0016 | sidebar dalam bahasa Amber: kamus (`AMBER_SIDEBAR_TEXT`) dan font cadangan (`AMBER_FONTS`) |
| 0017 | "Edit tombol" membuka editor kontrol Amber (`AMBER_EDITOR`, layar `RustEditorActivity`) |
| 0018 | Freecam+ jalan di layar sentuh; tombol kustom tidak lagi terkirim dua kali ke mod |
| 0019 | game tidak dijeda (dan tombol mesin tidak ikut tampil) saat editor kontrol Amber memegang fokus |
| 0020 | melengkapi 0018: berkas hook gerak Freecam+ yang tertinggal, tanpanya mod ini gagal dikompilasi dan dibuang dari mesin |
| 0021 | bahasa game mengikuti bahasa Amber (`AMBER_LANG`, sekali tiap bahasa Amber berubah) |
| 0022 | arah layar, laju layar, dan hindari poni dari Pengaturan > Rust (`AMBER_ORIENTATION`, `AMBER_DISPLAY_HZ`, `AMBER_AVOID_CUTOUT`) dibaca `GameActivity` |
| 0023 | layar judul: tombol Donate dan layar konfirmasinya dihapus |
| 0024 | penahan sentuhan: mesin melaporkan berapa lama thread game terjebak di satu panggilan (`nativeAmberBusy`) dan mengumumkan peralihan loading ke game 0,3 detik lebih dulu; launcher menelan sentuhan selama itu (`StarlingTouchGuard`) supaya Android tidak menampilkan "tidak ada tanggapan" |
| 0025 | mode mouse di menu: pengaturan Slide (trackpad) atau Click (langsung) dan kecepatan kursor dikirim launcher (`nativeAmberMouse`); di Slide, mesin memakai kursor virtual bawaannya di menu (geser jari menggerakkan kursor, ketuk mengklik, tahan sebentar lalu geser menyeret) |
| 0026 | saklar "Mouse geser jari" di sidebar Rust (bagian Kontrol) dan tombol Pointer yang menyalakan hal yang sama; nilainya (`virtual_mouse_enabled`) dan kecepatan kursor disamakan dengan Pengaturan lewat `RustControlSync`; di Slide menu memakai kursor virtual bawaan mesin, tahan 0,4 detik lalu geser menyeret slider |
| 0027 | Compile di dalam game (katalog > Mod > Compile) memakai layanan Compile Amber, bukan server Starling: alamat dan id mesin dibaca dari `native/amber-compile.txt` yang ditulis launcher; hasilnya dipasang di `native/compiled-<job>/` |

Patch 0008 sampai 0011 berasal dari [Fibrus-Launcher](https://github.com/ItsVynzzzz/Fibrus-Launcher).

### Penahan sentuhan (patch 0024)

Mesin membaca sentuhan di thread game-nya sendiri. Bila thread itu terjebak di satu panggilan yang lama (peralihan dari layar judul ke game bisa 7 detik di HP menengah, pemasangan paket shader juga lama), sentuhan menumpuk tak terbaca dan setelah 5 detik Android menampilkan "tidak ada tanggapan". Itu yang terjadi bila pemain mengetuk layar berulang kali saat game masih memuat.

- `amber_input::busy()` (di `resumed`, `window_event`, `device_event`, `about_to_wait`, `suspended`) mencatat kapan sebuah panggilan mulai; `busy_ms()` menjawab sudah berapa lama, dibaca `GameActivity.nativeAmberBusy` dari thread UI.
- Peralihan ke game diumumkan dulu (`long_job_soon`, 0,3 detik): mesin terus menggambar dan membaca sentuhan yang masuk, sementara launcher memasang penahan; baru lalu peralihan dimulai (`heavy()`). Tanpa aba-aba itu, sentuhan yang masuk beberapa milidetik sebelum penahan terpasang tetap menunggu di antrean jendela game dan memicu masalah yang sama.
- `StarlingTouchGuard` (proses `:rust`) memasang jendela bening tak berfokus di atas game selama laporan mesin panjang (aba-aba, atau lebih dari 0,5 detik di satu panggilan), menelan sentuhan, dan menampilkan tulisan kecil setelah 1 detik. Dilepas setelah mesin bebas tiga kali berturut-turut, dan dilepas sendiri setelah 40 detik supaya Android tetap bisa menawarkan menutup aplikasi bila mesin macet sungguhan. Tanpa penahan, tidak ada lapisan tambahan di atas game: FPS tidak terpengaruh.
- Keterbatasan: untuk macet yang tidak diumumkan, sentuhan yang masuk sebelum 0,5 detik pertama masih menunggu di antrean. Penahan menolong pemain yang mengetuk setelah layar terlihat beku, bukan yang jarinya sudah menyentuh layar sejak panggilan itu mulai.
- Mesin lama tanpa fungsi `nativeAmberBusy`: penahan berhenti sendiri dan mesin berjalan seperti biasa.

### Mode mouse di menu (patch 0025)

Pengaturan "Mode mouse di menu" (Slide atau Click) dan sensitivitas kursor sama dengan yang dipakai game Java. Di mesin Rust, menu tidak melewati jendela Amber (sentuhan langsung ke mesin), jadi pilihan itu dikirim ke mesin dan mesin yang menerapkannya.

Catatan penting: semua yang ada di bagian ini hanya berjalan bila `AMBER_CONTROLS=1`, dan launcher tidak pernah menulis nilai itu ke `horizon-args.txt` (yang ditulis hanya `AMBER_SIDEBAR` dan kawan-kawannya bila "Kontrol Amber" menyala). Jadi `StarlingOverlay` dan `amber_input::active()` tidak aktif di build biasa, dan jalur ini tidak terlihat oleh pemain. Jalur yang benar-benar dipakai adalah sidebar yang digambar mesin; lihat patch 0026 di bawah. Kode 0025 dibiarkan (tidak mengganggu), dan bagian `amber_mouse_hold` dipakai ulang oleh 0026.

- `StarlingOverlay` memanggil `StarlingBridge.mouse(slide, kecepatan)` tiap pilihan berubah (dan lagi begitu mesin berjalan); `GameActivity.nativeAmberMouse` meneruskannya ke `amber_input::set_mouse`.
- Tiap frame, `amber_mouse_mode` (mobile_controls.rs) menerapkannya ke kursor virtual bawaan mesin: Slide menyalakannya di menu, Click mematikannya (sentuh langsung, seperti sebelumnya). Diulang tiap frame karena `mobile_init`, muat ulang editor, dan layar pengaturan mesin mengembalikan cara langsung. Tidak ada yang disimpan ke berkas; launcher mengirimnya lagi tiap game dimulai.
- Di Slide, `amber_mouse_hold` menekan tombol kiri bila jari diam 0,4 detik di tempat yang sama, lalu melepasnya saat jari diangkat, sehingga slider dan scrollbar bisa diseret (di Java juga begitu). Ketukan biasa dan tahan tanpa geser tetap hanya satu klik.
- Kursor digambar mesin (`draw_pointer`), bukan jendela Amber, jadi tidak ada lapisan tambahan di atas game: FPS tidak terpengaruh.
- Seperti di Java, daftar di Slide digulir lewat scrollbar yang ditahan; menggulir dengan menggeser jari hanya ada di Click.
- Mesin lama tanpa fungsi `nativeAmberMouse`: panggilan gagal dan dicatat, menu tetap disentuh langsung seperti sebelumnya.

### Mouse geser jari di sidebar (patch 0026)

Sidebar yang digambar mesin (`android_amber_sidebar.rs`, aktif bila "Kontrol Amber" menyala) kini punya saklar "Mouse geser jari" di bagian Kontrol. Tombol bulat Pointer di baris atas sidebar memakai aksi yang sama dan berbingkai kuning saat menyala (sebelumnya tombol itu membalik nilai yang tidak pernah memunculkan kursor).

- Saklar itu adalah `virtual_mouse_enabled` milik mesin. Di bawah sidebar Amber, `amber_mouse_sync` (mobile_controls.rs) menurunkan sisanya darinya: bila menyala, `virtual_mouse_hidden` dan `menu_direct_pointer` mati sehingga mesin menggambar kursor virtualnya di menu (geser jari menggerakkan kursor, ketuk mengklik); bila mati, menu disentuh langsung seperti sebelumnya. Dipanggil dari `mobile_options_apply`, `mobile_init`, muat ulang editor, dan saat saklar ditekan, karena tiga yang pertama tadinya memaksa sentuh langsung.
- Di Slide, `amber_mouse_hold` (dari 0025) juga dijalankan di jalur gambar normal: jari diam 0,4 detik lalu digeser menahan tombol kiri, jadi slider dan scrollbar bisa diseret. Daftar digulir lewat scrollbar yang ditahan, seperti di Java.
- Penyimpanan dan Pengaturan: `RustControlSync` membawa dua nilai baru, `virtual_mouse_enabled` (Pengaturan "Mode mouse di menu": Slide = menyala) dan `virtual_mouse_sensitivity` (Pengaturan "Sensitivitas kursor virtual", 25 sampai 300 persen). Saat PLAY nilai Amber dikirim ke `horizon-touch.json`; saat kembali ke launcher perubahan dari sidebar disalin balik ke Pengaturan. Bawaan mesin untuk mouse (mati) berbeda dari bawaan Amber (Slide), jadi pada sinkronisasi pertama nilai Amber yang dikirim, bukan dibaca sebagai perubahan pemain.
- Saat saklar menyala, tombol "Mouse" bawaan mesin di bilah atas menu ikut muncul dan bisa menyembunyikan kursor sementara selama sesi itu. Itu perilaku mesin asal, dibiarkan.
- Kecepatan kursor tidak punya penggeser di sidebar; ia mengikuti Pengaturan.
- Bila "Kontrol Amber" mati, sidebar Amber tidak aktif dan mesin memakai menu bawaannya; tidak ada yang berubah.

### Kontrol Amber: editor, nilai, dan bahasa sidebar

Hanya berlaku bila "Kontrol Amber" menyala (Pengaturan > Rust). Dengan kontrol bawaan mesin tidak ada yang berubah: sidebar tidak ada dan "Edit tombol" memakai editor mesin.

- **Editor.** Tombol "Edit tombol" di sidebar menaikkan bit `EDIT` di keadaan layar (`amber_input.rs`, dibaca `GameActivity.nativeAmberState`). `StarlingOverlay.attachEditor` melihat bit itu dan membuka `RustEditorActivity` (Activity biasa di proses `:rust`, tema tembus pandang supaya game tetap terlihat) yang menampilkan `CustomGuiEditorScreen(isIngame = true)`, editor yang sama dengan di game Java: makro dan fitur Amber lain diatur di sini. Bukan lagi jendela (`Dialog`) tambahan di atas game: jendela itu penyebab tombol Kembali, fokus, dan penyimpanan rewel. Layar ini mengabari mesin (`nativeAmberEditOpened`); selama terbuka mesin tidak menggambar tombolnya, mengabaikan sentuhan, dan tidak menjeda game (`amber_input::editing`, patch 0019). Tombol SELESAI menyimpan (preset kontrol instance, atau layout global) lalu menutup layar; di `finish()` `RustTouchLayout.sync` menulis tata letak itu ke `horizon-touch.json` dan `nativeAmberEditClosed` membuat mesin membacanya lagi tanpa keluar dari game. Kembali sistem tidak menutup editor (ubahan tidak hilang diam-diam), hanya keluar dari Pratinjau. Layout global selalu dibaca ulang dari berkas saat editor dibuka dan saat PLAY (`RustTouchLayout`), karena proses `:rust` menyimpannya tanpa memberi tahu proses launcher. Bila layar editor Amber tidak tampil dalam ±3 detik, mesin membuka editornya sendiri; hasil editnya (posisi, ukuran, kepekatan) disalin balik ke Amber oleh `RustTouchLayout.pull`, lihat di bawah.
- **Salin balik dari editor mesin.** Tiap PLAY dan tiap penutupan editor Amber, `RustTouchLayout.sync` mencatat ke `amber-layout-applied.json` (di folder yang sama dengan `horizon-touch.json`) apa yang dikirim ke mesin per tombol: penempatan di tiga mode mesin, nilai tombol Amber, id tombol Amber, tombol+label (untuk mengenali tombol bila urutannya bergeser), id preset atau kosong untuk layout global, dan tinggi layar dp. `RustTouchLayout.pull` (saat kembali ke launcher di `MainActivity.onResume`, dan tepat sebelum `sync` di PLAY berikutnya) membandingkan `horizon-touch.json` dengan catatan itu; tombol yang berubah (pusat, ukuran, rasio lebar/tinggi, kepekatan; editor mesin hanya mengubah mode yang aktif, jadi tiap mode dibandingkan dengan catatannya sendiri) dihitung balik lewat kebalikan `placeOf` dan disimpan ke preset instance atau layout global, lalu catatan diperbarui. Tombol yang di Amber juga berubah sejak dikirim tidak disentuh (Amber menang, lalu terkirim saat PLAY). Widget gulir hotbar (dua tombol UP/DN di mesin) dihitung dari separuh yang digeser. Tidak ikut disalin: tombol baru atau yang dihapus di editor mesin, ganti tombol, label, tombol tahan/tembus, dan makro. Mode kidal dan ukuran tombol tidak mempengaruhi: mesin menyimpan posisi tanpa cermin dan tanpa skala (keduanya dikenakan saat menggambar).
- **Layer, kotak teks, gulir satu arah.** Layout Zalith 2 yang diimpor bisa membawa layer (lapisan tombol yang dibuka/ditutup tombol lain), kotak teks, dan tombol gulir naik/turun terpisah. Mesin tidak punya layer: `RustTouchLayout.plan` melewati tombol yang hanya mengatur layer, kotak teks, dan tombol di layer yang tersembunyi di awal; tombol di layer yang terlihat ikut seperti biasa. Gulir satu arah dikirim sebagai roda mouse naik/turun (token yang sama dengan separuh widget gulir), dan "tembus sentuhan" (`lookThrough`) menyalakan `passthrough` tombolnya. Di editor Amber semua layer tampil bersama (tidak ada pemilih layer), jadi tombol dari layer berbeda bisa bertumpuk.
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

## Compile mod Rust (`compile-service/`)

Pemain yang mengimpor mod `.hnmod` sendiri bisa mengompilasinya ke dalam mesin lewat GitHub, tanpa komputer. Satu jalur:
`RustCompileCard` (layar Mod, tab Terpasang) -> `RustCompile.start` -> `RustCompileClient` -> Cloudflare Worker
(`compile-service/worker/`) -> GitHub Actions di repo pembangun terpisah (`compile-service/workflows/compile.yml`) ->
Release `b-<job>` berisi `libhorizon_android.so` dan `status.json` -> diunduh dan dipasang di `files/starling/native/svc-<job12>/`.

- Pemasangan memakai pemuat yang sudah ada (`NativeMods.java`): `native/current` menunjuk kunci `svc-...`, berisi `for`
  (versionName), `apk` (stempel pasang), `engine` (isi aset `rust-engine-id.txt`), penanda `amber-compile`, dan
  `build.json` (daftar mod). `RustCompile.reconcile` membuangnya bila APK atau id mesin berubah (pemain harus compile ulang).
- `rust-engine-id.txt` ditulis `fetch-horizon-engine.sh` dari konfigurasi mesin (`<commit12>-<patch_set>-<hash patch>`)
  dan dikirim ke Worker supaya build memakai mesin yang sama dengan APK.
- `HORIZON_ENGINE_LIB_ONLY=1` di `build-horizon-engine.sh` membangun hanya pustaka (tanpa data dan APK) dan menulis
  `compiled.txt`; `HORIZON_ENGINE_REQUIRE_MODS` menggagalkan build bila mod yang diminta jatuh. Profil `fast` (tanpa LTO).
- `scripts/amber-compile-job.py` memeriksa kiriman di sisi runner: hanya `.hnmod`, maksimal 8 mod / 8 MB, dan semua
  dependensi harus sudah ada di `Cargo.lock` mesin (tanpa build.rs, proc-macro, `include!`, `env!`, `#[path]`, git/path).
- **Compile di dalam game.** Katalog mesin (Mod > Compile) memakai protokol yang sama (`POST /v1/build`, `GET /v1/job/<id>`, `/lib`)
  dan hanya bicara dengan layanan Amber: patch 0027 membaca `native/amber-compile.txt` (baris 1: URL layanan, baris 2: id mesin) yang
  ditulis `RustCompile.reconcile` dari `compile-service.txt` dan `rust-engine-id.txt`; tanpa berkas itu tombolnya tidak ada dan
  server Starling atau server buatan pemain tidak pernah dihubungi. Hasilnya masuk ke `native/compiled-<job>/` (dengan penanda
  `amber-compile`), dan launcher mengenalinya seperti hasil Compile dari kartu (`RustCompile.active`). Gateway menjawab mod pemain
  sebagai objek `{id, permissions}` dan memakai bahasa Inggris kecuali `?lang=id` (launcher). `status.json` hanya mencatat mod
  PEMAIN (bukan mod komunitas bawaan APK), karena mesin membandingkannya dengan daftar mod yang dinyalakan.
- **Impor lebih banyak format** (`NativeModImport`, kartu `RustGithubImportCard`). Semua bentuk diubah menjadi `.hnmod` baku sebelum
  `HorizonMods.install`: `.hmod` atau `.zip` yang membawa `horizon-native.json` (mesin juga memperlakukannya begitu), arsip `.zip`,
  `.tar.gz`, `.tgz`, `.tar` berisi banyak mod (bundel jadi, folder `.hnmod` yang belum dibungkus, atau folder sumber dengan
  `horizon-mixin.toml`, kedalaman 6, melewati folder titik, `target`, `node_modules`), dan link GitHub (rilis dengan `.hnmod`, kalau tidak
  arsip sumber dari codeload; hanya repo publik, tanpa token). Folder sumber dibungkus seperti `github_mods::pack` milik launcher
  desktop: manifest dari `[mod] id/version` dan `[compatibility] horizon_revision` (wajib), `game` 26.3, `mixins` = `ddd9700b...`, hanya
  berkas yang boleh ada di bundel (`.rs`, `.toml`, `data/`, README/LICENSE...). Path berbahaya, tautan simbolik, id ganda, lebih
  dari 512 berkas atau 64 MB per mod ditolak. Hasilnya diuji dengan `Bundle::read` milik mesin. `.smod` (Sunrise) ditolak dengan
  penjelasan: mesin ini tidak punya pemuatnya.
- Fitur tersembunyi sampai `app/src/main/assets/compile-service.txt` (satu baris, URL https Worker) ada. Cara menyiapkan
  repo pembangun, token, dan Worker: `compile-service/README.md`. Uji lokal: `node --test compile-service/worker/worker.test.mjs`.
