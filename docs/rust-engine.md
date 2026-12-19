# Mesin Rust

Pilihan **Rust** di Buat Instance menjalankan Minecraft Java 26.3 yang ditulis ulang dalam Rust. Tidak ada JVM, `client.jar`, atau mod Fabric/Forge.

Mesinnya [Starling](https://github.com/starling-client/starling) resmi (versi v0.9.x), yang sekarang berbasis [Sunrise](https://github.com/sunrise-org/sunrise). Mod memakai format `.smod`. Fork lama (starling-extras) dan perubahan `amber7` sudah dihapus. Yang tampil di aplikasi hanya UI Amber: layar peluncur milik Starling tidak dipakai.

## Cara kerja

- Sumber dipatok di `horizon-engine.properties` (`source_repo`, `commit` 40 digit). Sekarang tag `v0.9.3`.
- `scripts/build-horizon-engine.sh` mengambil sumber itu, menerapkan perubahan Amber (`third_party/horizon-patches/amber8`), lalu membangun lewat fungsi milik sumber sendiri (`packaging/android/build_apk.py`: `build_library`, `build_launchers`, `build_adrenotools`, `assets`). Flag build jadi selalu sama dengan proyek sumber. Rust-nya versi yang dipatok sumber (`tools/ci/rust-version`).
- Hasilnya diterbitkan sebagai Release `rust-engine-<commit>-amber8-<hash>-r<revisi>`; build APK hanya mengambilnya (`scripts/fetch-horizon-engine.sh`). Workflow Build APK membangun mesin otomatis bila Release-nya belum ada.
- Berkas resmi Minecraft (sekitar 500 MiB) diunduh launcher (`StarlingFiles`) dengan patokan `app/src/main/assets/starling-pins.json`. Berkas itu harus sama dengan `research-lock.json` sumber; build mesin berhenti bila beda.
- Data mesin ada di `files/starling`. Pemain offline dan sesi Microsoft diteruskan lewat `accounts/accounts.json`, `amber-session.json`, dan `sunrise-args.txt`.
- Mesin langsung masuk ke game karena launcher menulis `open_directly: true` di `android-launcher.json` dan penanda `launcher-play` tiap PLAY.

## Perubahan Amber (`amber8`)

Hanya dua, sengaja kecil supaya mudah dibuat ulang saat sumber naik versi. Diperiksa dengan `git apply --check` pada `v0.9.3`.

1. `0001-amber-folder-data-mesin`: data mesin di `files/starling`, tidak bercampur dengan data launcher (sisi Rust `android.rs` dan semua `getFilesDir()` di Java).
2. `0002-amber-aplikasi`: `R` milik aplikasi Amber, tanpa folder bersama di penyimpanan umum, dan tanpa pencarian pembaruan Starling.

## Belum dipindahkan dari mesin lama

Fitur ini ada di mesin lama dan belum ada di `amber8`: sidebar dan editor kontrol Amber, Discord Rich Presence, optimasi dalam game, nama bahasa Amber, tombol Compile milik Amber, mod bawaan, dan mod komunitas `.hnmod` (format ini tidak jalan lagi di Starling baru). Kode Kotlin-nya masih ada di repo tetapi belum terhubung. Tiap fitur dipindahkan satu per satu sebagai patch baru.

## Data mesin dan Kelola ruang

Data mesin ada di `files/starling` (bukan di Android/data). Isi yang sengaja tidak pernah dihapus oleh Amber: `saves/`, `mods/`, `resourcepacks/`, `shaderpacks/`, `screenshots/`, `profiles/`, `accounts/`, `resources/` (game yang sudah disiapkan), `options.txt`, `servers.dat`. Yang boleh dibersihkan lewat Pengaturan > Tentang > Penyimpanan data > Kelola ruang (`core/storage/SpaceCleaner.kt`): `minecraft/` dan `minecraft.dropped/` (unduhan resmi; hanya setelah `resources/assets/minecraft/sounds.json` ada), `preparer/` dan `.resources.starling-previous/` (sisa penyiapan), `native/<build>/` (hasil Compile), `logs/`, `crash-reports/`, `launcher/logs/`, `performance/`, `mod-browser/`, `import-inbox/`, `tmp/`, `.sunrise-cache/`, dan `files/horizon` (mesin Horizon lama; hanya setelah penanda `amber-horizon-copied` ada). Folder lain, mis. `moved-to-shared/`, hanya ditampilkan ukurannya. Menambah nama baru ke daftar hapus berarti menambah satu baris di `SpaceCleaner`, bersama pengujiannya.

## Menaikkan versi sumber

1. Ganti `commit` di `horizon-engine.properties`.
2. Salin `version`, `manifest_sha1`, `accepted_manifest_sha1`, `client_sha1`, `server_sha1` dari blok `minecraft` di `research-lock.json` sumber ke `starling-pins.json`.
3. Periksa `git apply --check` tiap patch `amber8` pada commit baru; buat ulang yang gagal.
4. Naikkan `revision` bila hanya skrip build yang berubah.

## Lisensi

Kode Sunrise setelah commit `de8b4e2526` memakai PolyForm Shield 1.0.0 dan Sunrise Additional Terms (`LICENSING.md` di sumber, ikut di APK). Intinya: fork harus gratis, sumbernya publik, ditandai tidak resmi, tanpa iklan atau fitur berbayar, dan tidak memakai layanan login, update, telemetri, atau tanda tangan milik Sunrise. Kode lama sebelum commit itu MIT. Cocoknya dengan GPL-3.0 launcher ini perlu ditinjau sebelum rilis.
