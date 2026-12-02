# Amber Lyrics (mod lirik untuk mesin Rust)

Mod native untuk mesin Rust yang menampilkan **lirik tersinkron** dari lagu yang sedang diputar di HP, langsung di layar game. Mod ini **ditulis sendiri untuk proyek ini** dan tidak memakai kode mod Java mana pun. Mod Fabric seperti LyricsZymu tidak bisa dijalankan di mesin Rust (tidak ada JVM), dan lisensinya (All Rights Reserved) tidak mengizinkan kodenya dipindahkan tanpa izin penulisnya, jadi ini fitur baru yang terpisah, bukan port.

Status: **eksperimental.** Sisi mod (parser LRC, sinkronisasi, tata letak, pembacaan berkas) lolos 32 uji unit di mesin pembangun dan terpasang bersih di atas sumber mesin yang dipatok, dan ikut lolos `cargo check` bersama 17 mod lain. Yang belum pernah diuji di perangkat: pengambilan lirik langsung dari lrclib.net, pendengar siaran Android (aturannya diuji dengan 13 skenario di mesin pembangun, bukan di HP), dan tampilan di layar game.

## Cara kerja

```
pemutar musik  ->  siaran (broadcast) Android  ->  NowPlayingBridge (Amber, proses :rust)
                                                      |
                              <folder game>/config/amber_lyrics/now_playing.json
                                                      |
                           mod amber_lyrics di mesin Rust (poll tiap 1 detik)
                                                      |
                        lrclib.net (judul + artis + durasi) -> lirik LRC -> cache -> HUD
```

1. **Amber** (`core/horizon/NowPlayingBridge.kt`) memasang pendengar siaran di proses mesin Rust selama game berjalan.
   Pendengar ini **tidak butuh izin apa pun**: tidak memakai "Akses notifikasi", tidak membaca notifikasi, dan tidak punya
   layanan latar. Alasannya: app yang dipasang dari luar Play Store (seperti APK Amber) yang mendeklarasikan izin pembaca
   notifikasi bisa diblokir Play Protect (menurut panduan Google untuk pengembang, di sebagian negara), dan Android 13+
   mengunci izin itu untuk app seperti itu sampai pengguna membuka "restricted settings".
2. Siaran yang dibaca (`NowPlayingBroadcast.kt`; hanya kunci judul, artis, album, panjang, posisi, dan status putar):
   Spotify (`com.spotify.music.metadatachanged` dan `playbackstatechanged`), siaran musik bawaan Android
   (`com.android.music.*`), Samsung Music, dan Amazon Music. Judul dan artis dipotong 256 karakter.
3. **Mod** membaca berkas itu, mencari lirik tersinkron di **lrclib.net** (`/api/get`, lalu `/api/search` bila perlu; hasil
   dicocokkan dengan durasi lagu, selisih paling lama 10 detik), menyimpannya di `config/amber_lyrics/cache/`, dan
   menggambarnya di HUD. Lagu yang sama tidak diunduh dua kali.

## Format berkas `now_playing.json`

Ditulis Amber, boleh juga ditulis alat lain (misalnya saat menguji):

```json
{
  "title": "Judul lagu",
  "artist": "Artis",
  "album": "Album",
  "duration_ms": 215000,
  "position_ms": 61250,
  "playing": true,
  "updated_at_ms": 1796000000000
}
```

- `title` wajib; berkas tanpa judul dianggap tidak ada lagu.
- `position_ms` dihitung maju oleh mod sejak `updated_at_ms` selama `playing` bernilai `true`, jadi berkas tidak perlu ditulis ulang tiap detik.
- Saat jeda, lirik tetap tampil sekitar 5 detik, lalu hilang. Berkas yang dihapus berarti tidak ada lagu.
- Berkas lebih dari 256 KiB diabaikan.

## Menyalakan

1. Bangun APK lewat **Build APK** seperti biasa. Mod ini adalah `community-mods/amber_lyrics-0.2.0.hnmod`; build mesin mengompilasinya ke dalam mesin bersama mod komunitas lain.
2. Di layar **Mod** (atau menu Options > Mods di dalam game), hidupkan **Amber Lyrics**. Bawaannya mati.
3. **Spotify:** buka pengaturan aplikasi Spotify dan hidupkan **Device Broadcast Status**. Tanpa itu Spotify tidak mengirim siaran
   dan aplikasi lain tidak bisa mengetahui lagunya. Pemutar lain tidak perlu diatur, asal mengirim siaran musik standar.
4. Masuk game, lalu ganti lagu atau tekan putar/jeda sekali.

## Tampilan dan pengaturan

Semua pengaturan ada di halaman mod (Options > Mods > Amber Lyrics, di dalam game) dan tersimpan sendiri-sendiri.

**Gaya siap pakai** (tombol *Style*, ketuk untuk ganti ke gaya berikutnya):

| Gaya | Isi |
| --- | --- |
| Classic | Kotak kaca gelap, teks putih kecil, di tengah. Sama seperti sebelum ada gaya. Ini bawaannya. |
| Clean (no background) | Tanpa kotak, teks putih 150% dengan bayangan. |
| Aesthetic | Tanpa kotak, huruf kecil semua, besar (200%), warna pink, agak transparan (75%). |
| Neon | Tanpa kotak, HURUF BESAR, cyan, 150%. |
| Collage | Tanpa kotak, kata-kata dalam ukuran campur, satu kata diputar tegak (lihat di bawah). |
| Collage on black | Sama seperti Collage, di atas kartu hitam pekat. |

Gaya hanya mengubah tampilan teks. Posisi di layar, baris berikutnya, pop-up judul, dan penyesuaian waktu tetap seperti yang kamu pilih. Bila kamu mengubah satu pengaturan tampilan, label berubah jadi *Custom*, dan ketukan berikutnya kembali ke gaya pertama (Classic).

**Pengaturan satu per satu:**

| Tombol | Pilihan |
| --- | --- |
| Layout | Lines (baris biasa) atau Collage (kata acak, lihat di bawah) |
| Background | Glass box (kotak kaca), Solid black (kartu hitam), atau None (tanpa latar) |
| Size | 100%, 150%, 200%, 300% (font game hanya satu ukuran, jadi teks diperbesar) |
| Color | White, Amber, Pink, Lavender, Cyan, Mint, Coral, atau Auto (warna baru tiap baris lirik) |
| Text shadow | Bayangan di belakang teks, berguna tanpa latar |
| Align | Center, Left, atau Right (teks dan sisi layar tempat lirik berada) |
| Position | Top, Middle, atau Above hotbar |
| Letters | As written, UPPERCASE, atau lowercase |
| Opacity | 100%, 75%, 50% |
| Collage: word on its side | Hidup/mati: satu kata diputar tegak pada Collage |
| Next line | Baris berikutnya, lebih redup |
| Song title popup | Judul lagu beberapa detik saat lagu berganti |
| Sync | Penyesuaian waktu (0, +250, +500, +1000, -1000, -500, -250 ms) untuk lagu yang liriknya terlalu cepat atau lambat |

**Collage:** kata-kata baris lirik yang sedang dinyanyikan ditata seperti poster tipografi. Satu kata (biasanya yang pendek) paling besar,
yang lain lebih kecil dengan ukuran berbeda-beda, geserannya di kolom berubah-ubah, kadang dua kata kecil berbagi satu baris, dan satu kata
diputar tegak (terbaca dari bawah ke atas) di kiri atau kanan. **Susunannya diacak untuk setiap baris lirik**: kata mana yang besar,
letaknya, dan kata mana yang tegak berbeda tiap baris, tetapi tetap stabil selama baris itu tampil (tidak berubah tiap frame). Urutan kata
tetap dari atas ke bawah. Baris dengan kurang dari tiga kata tidak punya kata tegak, dan baris yang panjang dikelompokkan jadi paling banyak
tujuh potong. Tampilan terlalu besar untuk layar otomatis diperkecil.

Batasnya: font game adalah font piksel bawaan Minecraft, satu ukuran dan satu jenis huruf. Ukuran lain dibuat dengan memperbesar font itu, jadi
hasilnya berpiksel dan tidak sehalus huruf bulat pada gambar contoh. Huruf yang tidak ada di font game (misalnya sebagian huruf non-Latin) mengikuti
cara font game menampilkannya.

## Privasi

- Judul, artis, dan durasi lagu dikirim ke **lrclib.net** (layanan lirik terbuka) untuk mencari lirik. Tidak ada data akun, perangkat, atau game yang dikirim.
- Amber tidak membaca notifikasi apa pun dan tidak menyimpan riwayat lagu. Satu-satunya berkas yang ditulis adalah `now_playing.json`; berkas itu dihapus tiap kali game Rust dibuka, saat lagu selesai, dan tidak dibuat bila folder data Rust belum ada.
- Mod berstatus mati sampai dihidupkan.
- Pendengar siaran hanya ada selama proses game Rust hidup. Aplikasi lain bisa mengirim siaran palsu ke pendengar itu; akibat terburuknya hanya judul dan artis yang salah di layar game.

## Berkas yang terlibat

| Berkas | Isi |
| --- | --- |
| `community-mods/amber_lyrics-0.2.0.hnmod` | Mod native (bundel mixin) yang dikompilasi ke dalam mesin oleh build mesin (`scripts/community-mods.py`) |
| `core/horizon/NowPlayingBridge.kt` | Memasang pendengar siaran di proses `:rust` dan menulis `now_playing.json` |
| `core/horizon/NowPlayingBroadcast.kt` | Aturan membaca siaran (tanpa kelas Android) |
| `NuxApplication.kt` | Memulai pendengar hanya di proses `:rust` |
| `core/horizon/HorizonMods.kt` | Nama dan keterangan mod di daftar Mod |
| `ui/components/RustSettingsSection.kt` | Grup Lirik di Pengaturan > Rust |

## Batas yang perlu diketahui

- Siaran hanya dikirim saat ada perubahan, jadi lirik baru muncul setelah lagu berganti atau diputar atau dijeda. Lagu yang sudah berjalan sebelum game dibuka belum diketahui sampai ada perubahan.
- Hanya pemutar yang mengirim siaran yang terdeteksi. Spotify (dengan Device Broadcast Status hidup) didukung penuh. Siaran musik standar Android, Samsung Music, dan Amazon Music dibaca sebisanya karena isi siarannya tidak sama antarpemutar. Pemutar lain, termasuk yang hanya memakai sesi media, tidak terdeteksi.
- Podcast Spotify: judul datang lewat siaran status dan panjangnya tidak dikirim; lirik tidak berlaku untuk podcast.
- Hanya lirik tersinkron yang ada di lrclib.net. Lagu yang tidak ada di sana hanya menampilkan pop-up judul dengan keterangan "(no synced lyrics)". Bila pencarian gagal karena jaringan (bukan karena lagunya tidak ada), mod mencoba lagi setelah 30 detik.
- Pengaturan di dalam game berbahasa Inggris (label mesin).
- Mod dikompilasi saat membangun mesin oleh penyisip bundel milik Amber (`scripts/amber-mixins.py`). Bila kompilasinya gagal, mod itu dibuang dan tidak muncul di daftar Mod; alasannya ada di `mod-log.txt` pada Release mesin.
