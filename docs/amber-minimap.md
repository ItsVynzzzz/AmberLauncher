# Amber Minimap (minimap untuk mesin Rust)

Mod native untuk mesin Rust yang menampilkan **peta kecil tanah di sekitar pemain** di salah satu sudut layar, dengan panah posisi, penanda utara, dan koordinat. Mod ini adalah pengganti minimap yang dulu ada di mesin.

Status: **eksperimental.** Logika mod (pemindaian kolom, pewarnaan, penyusunan gambar, pengaturan) lolos 16 uji unit di mesin pembangun, dan kode penghubung ke mesin diperiksa tipenya terhadap tanda tangan fungsi mesin di commit yang dipatok. Yang belum pernah dilakukan: dikompilasi bersama seluruh mesin dan dijalankan di perangkat. Tampilan, kecepatan di HP low end, dan perilaku di dunia besar masih perlu dicoba. Bila gagal dikompilasi, build membuang mod ini saja dan alasannya ada di `mod-log.txt` pada Release mesin.

## Kenapa mod, bukan bawaan mesin

Starling-extras (sumber mesin Rust) sengaja menghapus Minimap dan World Map: `docs/extras.md` di sumbernya menyebut keduanya tidak disertakan, dan patch `remove-worldmap-minimap.patch` membuang kodenya, termasuk kait `native_minimap` (API 360). Karena itu naik ke commit yang lebih baru tidak mengembalikannya. Amber Minimap memakai hanya kait yang masih ada: `native_hud`, `native_mods`, `native_settings`, `native_settings_click`, dan `native_mod_image` (API 355).

## Cara kerja

1. Tiap frame, mod memindai chunk di sekitar pemain dari yang terdekat, dengan jatah waktu sekitar 0,3 ms per frame, dan memindai ulang chunk yang berubah paling cepat sekali per detik.
2. Tiap kolom diwarnai seperti item peta di game: blok pertama yang punya warna peta dari atas ke bawah, warna air atau lava di atas fluida, bayangan menurut selisih tinggi dengan kolom di utaranya, dan kedalaman air.
3. Di dalam tanah, di Nether, atau di bawah atap, peta menampilkan lantai setinggi kepala pemain dan memotong dinding di ketinggian itu, bukan atapnya.
4. Gambar 128 x 128 disusun ulang hanya bila pemain bergerak atau berputar (paling sering 20 kali per detik) atau chunk berubah, lalu dikirim ke slot gambar mod (`native_mod_image`) dan digambar di sudut yang dipilih. Gambar dikirim ulang tiap 2 detik untuk berjaga bila slotnya terhapus.

## Pengaturan

Di layar Mod (atau Options > Mods dalam game), hidupkan **Amber Minimap**. Bawaannya mati. Halaman pengaturannya punya enam tombol yang berputar tiap diketuk:

| Tombol | Pilihan |
|---|---|
| Corner | kiri atas, kanan atas (bawaan), kiri bawah, kanan bawah |
| Size | 48, 64, 80 (bawaan), 96, 112 piksel layar |
| Range | 64, 128 (bawaan), 256, 384, 512 blok selebar peta |
| Turn with view | mati (utara di atas, bawaan) atau hidup (arah pandang di atas, ada huruf N di tepi) |
| Shape | persegi (bawaan) atau bulat |
| Coordinates | koordinat blok di bawah peta, hidup (bawaan) atau mati |

Peta ikut memberi ruang pada kotak lain di sudutnya dan tidak digambar di sudut yang sedang dipakai layar F3.

## Batas

- Hanya tanah: tidak ada penanda entitas, waypoint, atau peta seluruh dunia.
- Slot gambar mod (`horizon/modimage`) dipakai bersama: mod lain yang mengirim gambar ke slot itu akan bertabrakan dengan peta ini.
- Peta hanya sejauh chunk yang sudah dimuat (jarak render), dan dunia server yang chunk-nya tidak dikirim ke klien tidak akan tergambar.

## Lisensi dan asal kode

Cara mewarnai kolom dan menyusun gambar diadaptasi dari minimap yang dulu dikirim Horizon (horizon-rust/horizon-mods, Copyright (c) 2026 Ludovic Marie and the Horizon contributors, MIT). Pengaturan, cache tile, pengiriman gambar, penggambaran, dan penghubung ke mesin Starling ditulis untuk proyek ini. Teks lisensi ada di berkas `LICENSE` di dalam bundel `community-mods/amber_minimap-0.1.0.hnmod`.
