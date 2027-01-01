<div align="center">

<img src="docs/site/assets/icon-192.png" alt="Logo AmberLauncher" width="112" height="112">

# AmberLauncher

Launcher Minecraft Java Edition untuk Android.

[![Rilis terbaru](https://img.shields.io/github/v/release/ItsVynzzzz/AmberLauncher?include_prereleases&label=rilis)](https://github.com/ItsVynzzzz/AmberLauncher/releases)
[![Lisensi: GPL v3](https://img.shields.io/badge/Lisensi-GPLv3-blue.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)

[**Unduh**](#unduh) · [Cara mulai](#cara-mulai) · [Fitur](#fitur) · [Bantuan](#bantuan) · [Kredit](#lisensi-dan-kredit) · [Situs web](https://itsvynzzzz.github.io/AmberLauncher/) · [English](README.en.md)

</div>

> AmberLauncher adalah proyek independen dan tidak berafiliasi dengan Mojang Studios, Microsoft, maupun proyek pihak ketiga yang disebut di bawah.

## Tentang

AmberLauncher adalah launcher untuk memainkan Minecraft Java Edition di Android. Alurnya sederhana: buat instance, pasang mod bila perlu, lalu main.

- **Instance terpisah**: tiap instance punya versi, mod, dan pengaturan sendiri.
- **Setelan awal otomatis**: RAM game, skala resolusi, dan jarak pandang menyesuaikan RAM perangkat, dan semuanya bisa diubah.
- **Mod dan konten**: Vanilla, Fabric, Forge, dan NeoForge, dengan mod dari Modrinth dan CurseForge.

Tampilannya gelap transparan dengan aksen kuning amber. Laporan bug dan masukan dipersilakan.

## Unduh

APK tersedia di halaman **[Releases](https://github.com/ItsVynzzzz/AmberLauncher/releases)** atau lewat [situs web](https://itsvynzzzz.github.io/AmberLauncher/), lalu pasang di HP-mu.

**Kebutuhan:** Android 8.0 (API 26) atau lebih baru, RAM 3 GB ke atas (4 GB lebih nyaman), dan ruang kosong beberapa GB.

| Berkas | Untuk siapa |
|---|---|
| `AmberLauncher-<versi>-64bit-arm64-v8a-RECOMMENDED.apk` | **Pilihan utama.** Hampir semua HP keluaran beberapa tahun terakhir. Pilih ini bila ragu. |
| `AmberLauncher-<versi>-32bit-armeabi-v7a-OLD-PHONES-ONLY.apk` | Hanya untuk HP lama berCPU 32-bit. RAM game dibatasi sekitar 1,2 GB dan sebagian renderer tidak tersedia. Tidak selalu ada di setiap rilis. |

Pembaruan berikutnya bisa dipasang langsung dari dalam launcher (**Pengaturan > Pembaruan**).

## Cara mulai

1. **Buka AmberLauncher.** Tidak ada izin penyimpanan yang diminta. Data game (dunia, mod, instance) disimpan di folder AmberLauncher sendiri: `Android/data/com.itsvynzzzz.amberlauncher/files/amberlauncher`. Pengguna lama yang datanya masih di folder lama ditawari memindahkannya (bisa dibatalkan, dan tersedia juga di **Pengaturan > Penyimpanan data**).
2. **Tambahkan akun** di menu **Akun**: Microsoft untuk bermain online, atau offline untuk bermain sendiri.
3. **Buat instance** lewat **Buat Instance**: pilih versi Minecraft, lalu Vanilla, Fabric, Forge, atau NeoForge.
4. Di **Home**, tekan **UNDUH** dan tunggu selesai (butuh internet), lalu tekan **PLAY**.
5. Pasang mod, resource pack, dan shader lewat menu **Mod**.

## Fitur

**Game**
- **Banyak instance terpisah**, masing-masing dengan versi, mod, dan pengaturan sendiri.
- **Vanilla, Fabric (termasuk Legacy Fabric untuk Minecraft 1.7.10 sampai 1.13.2), Forge (1.7.10+), dan NeoForge (1.20.2+)**. Pencarian mod dan modpack otomatis disesuaikan dengan loader instance. Forge 1.12.2 ke bawah dan Legacy Fabric masih tahap uji.
- **Java bawaan**: Java 8, 17, 21, dan 25, tanpa perlu memasang apa pun.
- **Pilihan renderer**: Auto (disarankan), Krypton, LTW (untuk HP tanpa Vulkan, Minecraft 26.3 ke atas; hanya di APK 64-bit), GL4ES, Kopper Zink, Freedreno (Snapdragon Turnip), dan renderer dari aplikasi plugin seperti MobileGlues. Auto memakai plugin MobileGlues lebih dulu bila terpasang.

**Mod dan konten**
- **Modrinth dan CurseForge** langsung dari aplikasi: mod, modpack, resource pack, shader, dan datapack, lengkap dengan dependensinya. Pemasangan file manual juga bisa.
- **Buat instance langsung dari modpack**: di layar Buat Instance pilih Modpack, lalu pilih file `.mrpack` (Modrinth) atau `.zip` (CurseForge). Game, loader, dan semua mod terpasang sekaligus, tanpa perlu membuat instance kosong dulu. Modpack Quilt belum didukung.

**Kontrol**
- **Editor kontrol sentuh**: atur posisi, ukuran, dan tombol layar sesukamu.
- **Hotbar sentuh** gaya Bedrock: ketuk hotbar untuk memilih slot, juga dengan jari lain saat kamera sedang digeser. Bisa dimatikan di **Pengaturan > Kontrol**.
- **Controller (gamepad)** didukung, termasuk mod seperti Controlify.
- **Lari otomatis joystick** bisa dimatikan, dan tombol Shift/Ctrl/Alt di layar ikut terbaca sebagai modifier (misalnya Shift + klik di inventory).
- **Kamera dengan gyro**: putar kamera dengan menggerakkan HP (butuh sensor gyro). Dinyalakan dari menu dalam game, lengkap dengan sensitivitas dan opsi balik atas-bawah. Bawaan mati, dan sensor baru dipakai saat dinyalakan.

**Lainnya**
- **Akun** Microsoft, Ely.by, dan offline.
- **Rekam layar bawaan**: pilih *Game saja* atau *Dengan tombol*. Memakai encoder perangkat keras (bawaannya 720p/30 fps), hasilnya ada di Galeri (Movies/AmberLauncher). Suara game belum ikut terekam.
- **Mode streamer**: overlay di atas game berisi teks, gambar, link dengan kode QR, dan timer. Dinyalakan di **Pengaturan > Game > Mode streamer**; saat bermain, gagang kecil di tepi kiri layar membuka panel untuk menampilkan atau menyembunyikannya, dan tombol pengaturan di dalam game membuka sidebar kiri yang ringkas dengan tombol **Atur di layar**: geser overlay ke mana saja, cubit untuk mengubah ukuran, dan atur warna, opasitas, serta latar langsung di atas game.
- **Laporan crash** dengan opsi unggah log ke mclo.gs.
- **Pembaruan dari dalam aplikasi**, dengan APK 32-bit/64-bit dipilih otomatis. Yang ditawarkan hanya rilis bernomor; build uji tiap patch dan perubahan dokumen tidak memunculkan pembaruan.
- **Antarmuka multibahasa**: Indonesia, English, Español, Tiếng Việt, Português (Brasil), ภาษาไทย, 简体中文, dan Filipino.
- **Eksperimental**: dukungan mod TouchController dan mesin Rust.

**Belum didukung:** Forge untuk Minecraft 1.6.4 ke bawah, NeoForge untuk 1.20.1 ke bawah, dan Quilt.

## Bantuan

- **Game tertutup sendiri atau crash**: beri RAM game tidak lebih dari sekitar setengah RAM HP, tutup aplikasi lain, atau turunkan rasio resolusi di **Pengaturan**. Laporan crash bisa dilihat dari dalam aplikasi.
- **FPS rendah**: kecilkan jarak pandang, turunkan rasio resolusi, atau coba renderer lain di **Pengaturan**.
- **Mod tidak jalan**: pastikan loader dan versi Minecraft instance sama dengan yang dibutuhkan mod.
- **Menemukan bug?** Buka [Issue](https://github.com/ItsVynzzzz/AmberLauncher/issues) dan sertakan versi AmberLauncher, model HP dan versi Android, langkah yang menimbulkan masalah, serta log. Log yang dibagikan dari launcher sudah dibersihkan dari token dan kata sandi.
- **Punya ide atau mau ngobrol?** Gabung [Discord](https://discord.gg/NHNf9T4kuf) untuk memberi ide, melaporkan bug, dan bertanya.

## Privasi dan keamanan

- Kata sandi Microsoft tidak pernah disimpan; login memakai jendela OAuth resmi Microsoft.
- Aset dan pustaka Minecraft diunduh langsung dari server resmi Mojang dan dicocokkan dengan sidik jari (SHA-1) resminya.
- Semua sambungan internet memakai HTTPS.
- Cara memastikan APK asli dan cara melapor celah keamanan ada di [SECURITY.md](SECURITY.md).

## Untuk pengembang

Butuh JDK 17 dan Android SDK (compile SDK 37, min SDK 26).

```bash
git clone https://github.com/ItsVynzzzz/AmberLauncher.git
cd AmberLauncher
cp local.properties.example local.properties   # isi sdk.dir
./gradlew assembleRelease
```

## Lisensi dan kredit

AmberLauncher dirilis di bawah **GNU General Public License v3.0** (lihat [LICENSE](LICENSE)). Copyright © 2026 ItsVynzzzz untuk perubahan dan kode baru; kode dari proyek hulu tetap milik pembuatnya masing-masing.

AmberLauncher adalah turunan (fork) dari NUX Launcher, yang berbasis Zalith Launcher 2 dan PojavLauncher. Sesuai ketentuan tambahan Zalith Launcher 2, nama "ZalithLauncher" atau "ZL" tidak dipakai, dan keterangan *Unofficial Modified Version* serta pemberitahuan hak cipta tetap ditampilkan di aplikasi.

**Dasar proyek**

| Proyek | Pembuat | Lisensi |
|---|---|---|
| [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs) (sumber fork) | IsraaDeveloper | GPL-3.0 |
| [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2) | MovTery dan kontributor | GPL-3.0 |
| [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) | artdeell, khanhtran, dan tim | LGPL-3.0 |
| [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) | Tim FCL | GPL-3.0 |

**Komponen yang dipakai**

| Proyek | Pembuat | Lisensi |
|---|---|---|
| [Starling](https://github.com/starling-client/starling) (dulu Horizon Android; mesin Rust) | JuanLuci, Vasysik, dan kontributor | MIT |
| [Horizon](https://github.com/horizon-rust/horizon) (dasar Starling) | Ludovic Marie dan kontributor Horizon | MIT |
| [Starling Extras](https://github.com/CihuyAkz/starling-extras) (fork yang jadi sumber build, lalu dimodifikasi Amber) | CihuyAkz | MIT |
| [MobileGlues](https://github.com/MobileGlues/MobileGlues) | Tim MobileGlues | LGPL-2.1 |
| [LTW](https://github.com/MojoLauncher/LTW) (dibangun sekali lalu disimpan di repo, lihat `docs/ltw-renderer.md`) | artDev, SerpentSpirale, CADIndie | LGPL-3.0 |
| [GL4ES](https://github.com/ptitSeb/gl4es) | ptitSeb | MIT |
| [LWJGL](https://github.com/LWJGL/lwjgl3) | Tim LWJGL | BSD-3-Clause |
| [SDL3 dan sdl2-compat](https://github.com/libsdl-org/SDL) | Sam Lantinga dan kontributor | Zlib |
| [Mesa 3D](https://mesa3d.org/) (Zink, Turnip, VirGL) | Para kontributor Mesa | MIT |
| [ANGLE](https://angleproject.org/) | Para penulis proyek ANGLE | BSD-3-Clause |
| [ByteHook](https://github.com/bytedance/bhook) | ByteDance | MIT |
| [authlib-injector](https://github.com/yushijinhun/authlib-injector) | Yushijinhun | AGPL-3.0 |
| [TouchController](https://github.com/TouchController/TouchController) (klien proxy) | fifth_light | LGPL-3.0 |
| [Jetpack Compose dan Material 3](https://developer.android.com/jetpack/compose) | Android Open Source Project | Apache-2.0 |
| [OkHttp dan Okio](https://github.com/square/okhttp) | Square | Apache-2.0 |
| [sora-editor](https://github.com/Rosemoe/sora-editor) | Rosemoe | LGPL-2.1 |
| [skinview3d](https://github.com/bs-community/skinview3d) | Kent Rasmussen dan kontributor | MIT |
| Font Plus Jakarta Sans, Outfit, Space Grotesk, Chakra Petch, Nunito, Pixelify Sans, Doto | Para pembuat masing-masing font | SIL OFL 1.1 |

**Terima kasih**

- [Modrinth](https://modrinth.com) dan [CurseForge](https://www.curseforge.com/minecraft) atas katalog mod yang terbuka lewat API.
- [Ely.by](https://ely.by) atas sistem skin dan autentikasinya, serta [mclo.gs](https://mclo.gs) atas layanan berbagi log.
- Mojang Studios dan Microsoft atas Minecraft dan layanan loginnya.
- Tim [Fabric](https://fabricmc.net), [Forge](https://minecraftforge.net), [NeoForge](https://neoforged.net), dan [Quilt](https://quiltmc.org) atas mod loader yang didukung.
- Pembuat mod [Controlify](https://github.com/isXander/Controlify) dan TouchController, yang membuat bermain dengan controller dan layar sentuh lebih nyaman.
- Semua penguji dan pelapor bug yang membantu memperbaiki launcher ini.

*Minecraft* adalah merek dagang Mojang AB / Microsoft Corporation. AmberLauncher tidak menyertakan atau membagikan salinan game; untuk bermain online, kamu perlu akun Minecraft Java Edition yang sah.
