# Amber Minimap (minimap untuk mesin Rust)

Mod native untuk mesin Rust: **minimap** di salah satu sudut layar dengan **radar** pemain, mob, dan item, **waypoint** (di peta dan sebagai penanda di dunia, plus titik kematian otomatis), tombol zoom, mode gua, grid chunk, dan pengaturan opasitas. Ini pengganti minimap yang dulu ada di mesin.

Status: **eksperimental.** Versi 0.1.0 (peta saja) sudah terkompilasi di build Android mesin dan masuk ke pustaka. Versi 0.2.0 menambah radar, waypoint, dan tombol; logikanya lolos 25 uji unit dan kode penghubungnya diperiksa tipenya terhadap tanda tangan fungsi mesin di commit yang dipatok, tetapi belum melewati build mesin penuh dan belum diuji di perangkat. Bila gagal dikompilasi, build membuang mod ini saja dan alasannya ada di `mod-log.txt` pada Release mesin.

## Kenapa mod, bukan bawaan mesin

Starling-extras (sumber mesin Rust) sengaja menghapus Minimap dan World Map: `docs/extras.md` di sumbernya menyebut keduanya tidak disertakan, dan patch `remove-worldmap-minimap.patch` membuang kodenya, termasuk kait `native_minimap` (API 360). Naik ke commit yang lebih baru tidak mengembalikannya. Amber Minimap hanya memakai kait yang masih ada: `native_hud`, `native_mods`, `native_settings`, `native_settings_click`, `native_key`, `native_screen_opening`, `native_mod_image` (API 355), dan `native_camera`.

## Fitur

- **Peta**: warna tanah seperti item peta di game (bayangan menurut tinggi, kedalaman air). Di dalam tanah, di Nether, atau di bawah atap, peta menampilkan lantai setinggi kepala, bukan atapnya.
- **Radar**: titik putih untuk pemain lain, merah untuk monster, hijau untuk mob ramah, kuning untuk item di tanah. Tiap jenis bisa dimatikan. Makhluk yang jauh di atas atau di bawah digambar lebih kecil.
- **Waypoint**: kotak berwarna di peta (di tepi peta bila di luar jangkauan) dan penanda belah ketupat di dunia dengan nama dan jarak.
  - Ditambah dengan tombol "Add a waypoint here" di halaman pengaturan, atau dengan tombol B.
  - Saat kamu mati, **titik kematian** (merah, bernama "Death") dibuat otomatis di tempat kamu mati. Hanya yang terakhir per dimensi yang disimpan.
  - Daftar waypoint dunia dan dimensi yang sedang dipakai ada di halaman pengaturan: ketuk untuk menampilkan atau menyembunyikan, ketuk "Delete" untuk menghapus.
  - Waypoint disimpan per dunia: folder simpanan di single player, atau seed server (hash) di server.
- **Zoom**: tombol `=` (perbesar) dan `-` (perkecil), atau tombol Range di pengaturan. Tombol B menambah waypoint. Ketiganya bisa diganti di Options > Mods dan, di layar sentuh, dipasang pada tombol kustom di editor kontrol Amber (tombol kustom yang mengirim tombol keyboard sampai ke mod).
- **Cave mode**: Auto (bawaan), Never (selalu permukaan), Always (selalu lantai).
- **Chunk grid**: garis batas chunk di peta (hanya saat jarak pandang peta 256 blok atau kurang).
- **Opacity**: 100, 75, atau 50 persen.
- **Koordinat** di bawah peta. Di Nether ada baris kedua dengan kolom overworld yang sepadan (dikali 8), berguna untuk menyusun portal.

## Pengaturan

Layar Mod (atau Options > Mods dalam game): hidupkan **Amber Minimap**, bawaannya mati. Tiap tombol berputar tiap diketuk:

| Tombol | Pilihan |
|---|---|
| Corner | kiri atas, kanan atas (bawaan), kiri bawah, kanan bawah |
| Size | 48, 64, 80 (bawaan), 96, 112 piksel layar |
| Range | 64, 128 (bawaan), 256, 384, 512 blok selebar peta |
| Turn with view | mati (utara di atas) atau hidup (arah pandang di atas, ada huruf N di tepi) |
| Shape | persegi (bawaan) atau bulat |
| Coordinates | hidup (bawaan) atau mati |
| Cave mode | Auto, Never, Always |
| Chunk grid | mati (bawaan) atau hidup |
| Opacity | 100%, 75%, 50% |
| Radar, players / hostile mobs / friendly mobs / items | pemain, monster, dan mob ramah hidup, item mati (bawaan) |
| Waypoints on the map / in the world | hidup (bawaan) |

## Cara kerja singkat

Tiap frame mod memindai chunk di sekitar pemain dari yang terdekat dengan jatah waktu sekitar 0,3 ms, memindai ulang chunk yang berubah paling cepat sekali per detik, menyusun gambar 128 x 128 hanya bila pemain bergerak, berputar, atau chunk berubah (paling sering 20 kali per detik), lalu mengirimnya ke slot gambar mod. Radar dan waypoint digambar di atasnya per frame dari data mob, item, dan waypoint yang sudah ada di klien.

## Batas

- **Tidak ada**: slime chunk (klien tidak tahu seed dunia), peta cahaya, nama biome, peta seluruh dunia, mengganti nama waypoint, dan pembagian waypoint antar pemain. Nama waypoint otomatis: "Waypoint 1", "Waypoint 2", dan seterusnya.
- Radar hanya menampilkan apa yang klien tahu: mob di luar jarak simulasi atau jarak render tidak muncul, dan makhluk tak terlihat (misalnya dengan ramuan) disembunyikan.
- Penanda di dunia memakai kamera frame sebelumnya, jadi sedikit tertinggal saat kamera diputar cepat.
- Dua server dengan seed yang sama berbagi daftar waypoint, karena server dikenali dari hash seed.
- Slot gambar mod (`horizon/modimage`) dipakai bersama: mod lain yang mengirim gambar ke slot itu akan bertabrakan dengan peta ini.

## Lisensi dan asal kode

Cara mewarnai kolom dan menyusun gambar diadaptasi dari minimap yang dulu dikirim Horizon (horizon-rust/horizon-mods, Copyright (c) 2026 Ludovic Marie and the Horizon contributors, MIT). Radar, waypoint, penanda dunia, pengaturan, cache tile, pengiriman gambar, penggambaran, dan penghubung ke mesin Starling ditulis untuk proyek ini. Teks lisensi ada di berkas `LICENSE` di dalam bundel `community-mods/amber_minimap-0.2.0.hnmod`.
