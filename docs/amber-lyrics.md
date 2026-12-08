# Amber Lyrics (mod lirik untuk mesin Rust)

Mod native untuk mesin Rust yang menampilkan **lirik tersinkron** dari lagu yang sedang diputar di HP, langsung di layar game. Mod ini **ditulis sendiri untuk proyek ini** dan tidak memakai kode mod Java mana pun. Mod Fabric seperti LyricsZymu tidak bisa dijalankan di mesin Rust (tidak ada JVM), dan lisensinya (All Rights Reserved) tidak mengizinkan kodenya dipindahkan tanpa izin penulisnya, jadi ini fitur baru yang terpisah, bukan port.

Status: **eksperimental.** Sisi mod (parser LRC, sinkronisasi, tata letak, pembacaan berkas) lolos 67 uji unit di mesin pembangun dan terpasang bersih di atas sumber mesin yang dipatok, dan ikut lolos `cargo check` bersama mod lain. Yang belum pernah diuji di perangkat: pengambilan lirik langsung dari lrclib.net, pendengar siaran Android (aturannya diuji dengan 13 skenario di mesin pembangun, bukan di HP), dan tampilan di layar game (huruf, animasi, kolase, dan Kinetic typography hanya dilihat lewat penggambar perangkat lunak di mesin pembangun; efek Hand sway baru diuji lewat perhitungan, belum dilihat bergerak di layar). Panel pengaturan (tombol K) juga baru diuji lewat perhitungan dan penggambar perangkat lunak, belum dibuka di perangkat.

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

1. Bangun APK lewat **Build APK** seperti biasa. Mod ini adalah `community-mods/amber_lyrics-0.5.0.hnmod`; build mesin mengompilasinya ke dalam mesin bersama mod komunitas lain.
2. Di layar **Mod** (atau menu Options > Mods di dalam game), hidupkan **Amber Lyrics**. Bawaannya mati.
3. **Spotify:** buka pengaturan aplikasi Spotify dan hidupkan **Device Broadcast Status**. Tanpa itu Spotify tidak mengirim siaran
   dan aplikasi lain tidak bisa mengetahui lagunya. Pemutar lain tidak perlu diatur, asal mengirim siaran musik standar.
4. Masuk game, lalu ganti lagu atau tekan putar/jeda sekali.

## Panel pengaturan (tombol K)

Selain halaman mod di Options, Amber Lyrics punya panel pengaturan sendiri yang digambar oleh mod (bukan tombol-tombol Minecraft). Saat bermain di dunia, tekan **K** untuk membukanya; tekan K lagi atau **Esc** untuk menutup. Panelnya berbahasa Indonesia atau Inggris (tombol ID dan EN di pojok kanan atas).

- **Utama:** lagu yang sedang diputar, status lirik (mencari, ditemukan, belum ada lirik tersinkron, tidak ada internet), dan kartu **"Mod ini butuh Spotify"** berisi tiga langkah menyalakan Device Broadcast Status.
- **Gaya:** gaya siap pakai.
- **Teks:** huruf, besar kecil huruf, ukuran (slider), kejelasan (slider), warna (titik warna), cahaya, bayangan, dan kotak latar.
- **Gerak:** susunan (dengan penjelasan singkat tiap susunan), cara muncul, kata berdiri miring, berapa lama kata bertahan (slider), dan Hand sway (slider).
- **Posisi:** rata, letak, penyelarasan waktu (slider), baris berikutnya, judul lagu, dan **tombol panel**.

Pratinjau langsung (lirik contoh yang memakai susunan dan gaya yang sedang dipilih) tampil di sisi kanan; di layar sempit ia ada di atas halaman. Setiap perubahan langsung tersimpan dan dipakai lirik di game. Halaman yang panjang digulir dengan menggeser jari atau roda mouse; tombol panah kiri dan kanan di keyboard pindah halaman.

**Mengganti tombol:** di halaman Posisi, bagian *Panel key*, ketuk **Ganti** lalu tekan tombol baru (Esc membatalkan). **Atur ulang** kembali ke tombol yang dipilih di Options > Controls (bawaannya K). Kalau K sudah dipakai mod lain, pilih tombol lain di sini.

## Tampilan dan pengaturan

Semua pengaturan ada di panel (tombol K, lihat di atas) dan juga di halaman mod (Options > Mods > Amber Lyrics, di dalam game), dan tersimpan sendiri-sendiri.

**Gaya siap pakai** (tombol *Style*, ketuk untuk ganti ke gaya berikutnya):

| Gaya | Isi |
| --- | --- |
| Classic | Kotak kaca gelap, teks putih kecil dengan font game, di tengah. Sama seperti sebelum ada gaya. Ini bawaannya. |
| Clean (no background) | Tanpa kotak, teks putih 150% dengan huruf bulat dan bayangan. |
| Aesthetic | Tanpa kotak, huruf kecil semua, huruf tipis dan renggang, besar (200%), pink, agak transparan, bercahaya, masuk dengan meluncur naik. |
| Neon | Tanpa kotak, HURUF BESAR tebal bulat, cyan, 150%, bercahaya, masuk dengan efek "pop". |
| Collage | Tanpa kotak, kata-kata huruf tebal bulat dalam ukuran campur yang disusun satu per satu (lihat di bawah). |
| Collage on black | Sama seperti Collage, di atas kartu hitam pekat. |
| Dreamy collage | Kolase huruf tipis warna lavender, huruf kecil semua, bercahaya, kata-katanya melayang pelan. |
| Kinetic typography | Tanpa kotak, HURUF BESAR tebal bulat berwarna putih yang ditumpuk rapat, rata kanan, masuk dengan efek "pop", dengan Hand sway menyala (lihat di bawah). Untuk tampilan seperti acuannya, atur Position ke Middle. |

Gaya hanya mengubah tampilan teks. Posisi di layar, baris berikutnya, pop-up judul, dan penyesuaian waktu tetap seperti yang kamu pilih. Bila kamu mengubah satu pengaturan tampilan, label berubah jadi *Custom*, dan ketukan berikutnya kembali ke gaya pertama (Classic).

**Pengaturan satu per satu:**

| Tombol | Pilihan |
| --- | --- |
| Layout | Lines (baris biasa), Collage (one line at a time: kata acak untuk baris yang sedang dinyanyikan), Collage (builds up: kata-kata ditumpuk terus, lihat di bawah), atau Kinetic typography (kata-kata ditumpuk rapat seperti poster tipografi bergerak, lihat di bawah) |
| Font | Pixel (font game), Rounded, Thin airy, Heavy rounded, atau Rounded italic |
| Animation | None, Fade, Slide up, Pop, Typewriter, atau Float (cara kata/baris muncul) |
| Background | Glass box (kotak kaca), Solid black (kartu hitam), atau None (tanpa latar) |
| Size | 100%, 150%, 200%, 300% (font game hanya satu ukuran, jadi teks diperbesar) |
| Color | White, Amber, Pink, Lavender, Cyan, Mint, Coral, atau Auto (warna baru tiap baris lirik) |
| Glow | Cahaya halus di sekitar huruf |
| Text shadow | Bayangan di belakang teks, berguna tanpa latar |
| Align | Center, Left, atau Right (teks dan sisi layar tempat lirik berada) |
| Position | Top, Middle, atau Above hotbar |
| Letters | As written, UPPERCASE, atau lowercase |
| Opacity | 100%, 75%, 50% |
| Word on its side | Hidup/mati: kadang satu kata diputar tegak (pada Collage, atau sebagai label di tepi tumpukan pada Kinetic typography) |
| Words stay | Berapa lama sebuah kata atau baris bertahan di Collage (builds up) dan Kinetic typography sebelum hilang: 5, 9, 14, atau 22 detik |
| Next line | Baris berikutnya, lebih redup |
| Song title popup | Judul lagu beberapa detik saat lagu berganti |
| Sync | Penyesuaian waktu (0, +250, +500, +1000, -1000, -500, -250 ms) untuk lagu yang liriknya terlalu cepat atau lambat |
| Hand sway | Off, Light, Normal, atau Strong: seberapa jauh teks tertinggal saat kamera diputar (lihat di bawah) |

**Font:** selain font game (Pixel), ada empat font yang digambar sendiri oleh mod: Rounded (bulat), Thin (tipis dan renggang), Heavy (tebal bulat), dan Italic (bulat miring). Hurufnya digambar dari garis (bukan berkas TTF), jadi tajam di ukuran berapa pun. Mencakup huruf Latin besar/kecil, angka, tanda baca umum, dan huruf beraksen (é, ñ, ç, ü, dan sejenisnya). Bila sebuah baris berisi huruf yang tidak ada di sini (misalnya huruf Jepang, Korea, Cina, Arab, atau Thai), baris itu dipakaikan font game, supaya tidak ada huruf yang hilang.

**Animasi:** Fade (bawaan), Slide up (naik sambil muncul), Pop (membesar sedikit lalu mengendap), Typewriter (huruf muncul satu per satu), dan Float (melayang pelan naik turun). Pada Typewriter, huruf muncul berurutan lintas baris yang terpotong. Pop-up judul lagu dan baris berikutnya tidak beranimasi.

**Collage (one line at a time):** kata-kata baris lirik yang sedang dinyanyikan ditata seperti poster tipografi. Satu kata (biasanya yang pendek) paling besar, yang lain lebih kecil dengan ukuran berbeda-beda, dan satu kata bisa diputar tegak (terbaca dari bawah ke atas). Susunannya diacak untuk setiap baris lirik dan stabil selama baris itu tampil.

**Collage (builds up):** kata-kata disusun terus-menerus di satu kanvas. Baris baru tidak menghapus baris lama: kata-kata baru muncul satu per satu (berurutan sesuai bacaan, dengan jeda acak) di tempat acak yang kosong, dengan ukuran acak (satu kata paling besar tiap baris, kadang satu kata tegak). Setiap kata bertahan sekitar waktu yang kamu pilih di *Collage: words stay* (dengan variasi acak 65% sampai 135%, minimal 2,5 detik), lalu memudar dan hilang **sendiri-sendiri**, bukan sekaligus. Bila kanvas penuh, kata yang menghalangi tempat kata baru dihilangkan satu per satu (selang 0,35 detik) dan paling banyak 18 kata ada sekaligus. Kanvas paling besar 400 x 180 piksel layar dan mengikuti ukuran layar. Susunan di-reset bila font, ukuran, huruf, layout, atau lama bertahan diubah.

**Kinetic typography:** gaya poster tipografi bergerak. Kata-kata lirik ditumpuk rapat satu di bawah yang lain dengan huruf besar dan tebal, dan tiap baris lirik mendapat susunan baru yang acak. Satu baris tampilan berisi satu kata, atau dua kata pendek berdampingan, dan lebarnya dibuat hampir memenuhi kolom (ada yang penuh, ada yang lebih sempit dan rata kiri, kanan, atau tengah), jadi ukuran hurufnya berbeda-beda; satu kata paling besar. Kata-kata muncul berurutan sesuai bacaan dan terus ditumpuk ke bawah dari lirik ke lirik. Bila tumpukan sudah penuh, baris paling atas hilang dan baris di bawahnya bergeser naik dengan mulus. Bila *Word on its side* hidup, kadang satu kata pendek dipisah dan berdiri tegak di tepi kiri atau kanan tumpukan seperti label (misalnya "CLIMATE" pada tangkapan layar game Riders yang jadi acuannya). *Words stay* mengatur berapa lama sebuah baris bertahan. Paling cocok dengan font Heavy rounded dan HURUF BESAR; semuanya sudah diatur di gaya siap pakai Kinetic typography.

**Hand sway:** teks tertinggal sedikit saat kamera diputar atau didongakkan, lalu melenting kembali ke tempatnya, seperti dipegang di tangan di depan layar. Memutar ke kanan menggeser teks ke kiri sebentar, mendongak ke atas menggesernya ke bawah. Kata yang lebih besar dianggap lebih dekat sehingga bergeser lebih jauh daripada kata kecil, dan latar (bila ada) ikut bergeser. Kekuatannya: Off (bawaan), Light, Normal, Strong. Ini efek 2D di layar yang membaca arah kamera dari game, bukan objek 3D yang benar-benar menempel pada model tangan. Setelah jeda tanpa gambar (menu, layar muat) teks mulai lagi dari posisi diam, dan pergeserannya dibatasi supaya tidak terlempar jauh saat kamera melompat. Sway ikut disimpan di gaya siap pakai, jadi memilih gaya lain mematikannya lagi.

Batasnya: font game (Pixel) adalah font piksel bawaan Minecraft, satu ukuran dan satu jenis huruf, jadi ukuran lain dibuat dengan memperbesarnya dan hasilnya berpiksel. Font buatan mod (Rounded, Thin, Heavy, Italic) lebih halus tetapi hanya untuk huruf Latin seperti di atas. Saat huruf sedang memudar, bagian bengkok yang bertumpuk bisa tampak sedikit lebih terang. Pada font Pixel, cahaya (Glow) tidak dipakai untuk kata yang diputar tegak.

## Privasi

- Judul, artis, dan durasi lagu dikirim ke **lrclib.net** (layanan lirik terbuka) untuk mencari lirik. Tidak ada data akun, perangkat, atau game yang dikirim.
- Amber tidak membaca notifikasi apa pun dan tidak menyimpan riwayat lagu. Satu-satunya berkas yang ditulis adalah `now_playing.json`; berkas itu dihapus tiap kali game Rust dibuka, saat lagu selesai, dan tidak dibuat bila folder data Rust belum ada.
- Mod berstatus mati sampai dihidupkan.
- Pendengar siaran hanya ada selama proses game Rust hidup. Aplikasi lain bisa mengirim siaran palsu ke pendengar itu; akibat terburuknya hanya judul dan artis yang salah di layar game.

## Berkas yang terlibat

| Berkas | Isi |
| --- | --- |
| `community-mods/amber_lyrics-0.5.0.hnmod` | Mod native (bundel mixin) yang dikompilasi ke dalam mesin oleh build mesin (`scripts/community-mods.py`) |
| `core/horizon/NowPlayingBridge.kt` | Memasang pendengar siaran di proses `:rust` dan menulis `now_playing.json` |
| `core/horizon/NowPlayingBroadcast.kt` | Aturan membaca siaran (tanpa kelas Android) |
| `NuxApplication.kt` | Memulai pendengar hanya di proses `:rust` |
| `core/horizon/HorizonMods.kt` | Nama dan keterangan mod di daftar Mod |
| `ui/components/RustSettingsSection.kt` | Grup Lirik di Pengaturan > Rust |

## Batas yang perlu diketahui

- Panel pengaturan hanya bisa dibuka saat bermain di dunia, bukan di menu judul. Sentuhan layar diperlakukan seperti mouse (ketuk menekan, geser menggulir); itu belum dicoba di HP.
- Siaran hanya dikirim saat ada perubahan, jadi lirik baru muncul setelah lagu berganti atau diputar atau dijeda. Lagu yang sudah berjalan sebelum game dibuka belum diketahui sampai ada perubahan.
- Hanya pemutar yang mengirim siaran yang terdeteksi. Spotify (dengan Device Broadcast Status hidup) didukung penuh. Siaran musik standar Android, Samsung Music, dan Amazon Music dibaca sebisanya karena isi siarannya tidak sama antarpemutar. Pemutar lain, termasuk yang hanya memakai sesi media, tidak terdeteksi.
- Podcast Spotify: judul datang lewat siaran status dan panjangnya tidak dikirim; lirik tidak berlaku untuk podcast.
- Hanya lirik tersinkron yang ada di lrclib.net. Lagu yang tidak ada di sana hanya menampilkan pop-up judul dengan keterangan "(no synced lyrics)". Bila pencarian gagal karena jaringan (bukan karena lagunya tidak ada), mod mencoba lagi setelah 30 detik.
- Pengaturan di dalam game berbahasa Inggris (label mesin).
- Hand sway hanya menggeser teks di layar (2D). Efeknya belum pernah dilihat bergerak di perangkat; kekuatan Light sampai Strong dipilih lewat perhitungan, jadi mungkin perlu disetel setelah dicoba di HP.
- Karena isi mod berubah, build mesin berikutnya menghasilkan rilis mesin baru; peluncur mengunduh mesin itu sekali.
- Mod dikompilasi saat membangun mesin oleh penyisip bundel milik Amber (`scripts/amber-mixins.py`). Bila kompilasinya gagal, mod itu dibuang dan tidak muncul di daftar Mod; alasannya ada di `mod-log.txt` pada Release mesin.
