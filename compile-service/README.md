# Layanan "Compile mod Rust" Amber

Mod native mesin Rust (`.hnmod`) adalah kode Rust yang ikut dikompilasi ke dalam pustaka mesin, jadi tidak bisa
ditambahkan di HP begitu saja. Layanan ini membiarkan pemain mengompilasinya sendiri dari aplikasi, gratis, lewat
GitHub Actions: pemain memilih `.hnmod`, aplikasi mengunggahnya, server membangun mesin Amber yang sama + mod itu, lalu
aplikasi mengunduh pustaka hasilnya dan memakainya menggantikan pustaka bawaan APK.

Tombol Compile di aplikasi baru muncul setelah alamat gateway diisi (langkah 4). Tanpa itu tidak ada yang berubah.

## Cara kerjanya

```
Aplikasi ──POST mod──▶ Gateway (Cloudflare Worker) ──dispatch──▶ GitHub Actions (repo pembangun)
   ▲                         │  ▲                                    │ 1. ambil mod dari gateway
   │ cek status tiap 15 dtk  │  └── kabar "membangun"/"gagal" ───────┤ 2. periksa mod (aturan + crate)
   │                         │                                       │ 3. build mesin Amber + mod (profil fast)
   └── unduh libhorizon_android.so dari Release publik ◀─────────────┘ 4. terbit Release b-<job> (job `publish`)
```

- **Gateway** (`worker/worker.js`) hanya perantara kecil: menyimpan mod sebentar, menyuruh GitHub membangun, dan
  menjawab status. Library tidak lewat gateway; ia terbit sebagai berkas Release publik dan aplikasi mengunduhnya dari sana.
- **Workflow** (`workflows/compile.yml`) ada di repo pembangun. Logikanya ada di `scripts/amber-compile-job.py` dan
  `scripts/build-horizon-engine.sh` (mode `HORIZON_ENGINE_LIB_ONLY`) milik AmberLauncher, jadi bisa diperbarui lewat patch.
- Mod yang sama (isi sama, mesin sama) hanya dibangun sekali: permintaan berikutnya langsung dapat hasil yang ada.

## Pemasangan (sekali, tanpa komputer)

1. **Repo pembangun.** Buat repo **publik** baru di akunmu (mis. `AmberCompile`), dengan satu berkas apa saja (README) supaya
   tidak kosong. Repo publik: menit GitHub Actions gratis dan tanpa batas. Lalu Add file > Create new file, namai
   `.github`, ketik `/` (garis miring, otomatis jadi folder), `workflows`, `/` lagi, lalu `compile.yml`. Tempel isi
   `compile-service/workflows/compile.yml` dan commit.
   Bila repo AmberLauncher-mu bukan `ItsVynzzzz/AmberLauncher`, ganti `AMBER_REPO` di bagian `env:` berkas itu.
2. **Token GitHub untuk gateway.** GitHub > Settings > Developer settings > Fine-grained personal access tokens > Generate.
   Resource owner: akunmu. Repository access: *Only select repositories* > hanya repo pembangun. Permissions >
   Repository > **Actions: Read and write** (hanya itu). Salin tokennya (dipakai di langkah 3).
3. **Gateway di Cloudflare** (akun gratis, tanpa kartu):
   - Workers & Pages > Create > Worker, namai `amber-compile`, Deploy, lalu Edit code: ganti seluruh isinya dengan
     `compile-service/worker/worker.js` dan Deploy.
   - Storage & Databases > KV > Create namespace `amber-compile-jobs`. Di Worker > Settings > Bindings > Add > KV
     namespace: variable name **`JOBS`**, pilih namespace tadi.
   - Worker > Settings > Variables and Secrets: tambah variabel teks `GH_REPO` = `akunmu/AmberCompile`, `GH_WORKFLOW` =
     `compile.yml`, `GH_REF` = `main` (nama cabang bawaan repo pembangun), `DAILY_LIMIT` = `120`, `PER_IP_LIMIT` = `6`; dan dua
     **Secret**: `GH_TOKEN` (token langkah 2) dan `RUNNER_SECRET` (karakter acak panjang, bebas; tidak perlu diingat).
   - Buka alamat Worker (`https://amber-compile.NAMAKAMU.workers.dev/`): harus tampil `{"ok":true,"service":"amber-compile"}`.
4. **Hidupkan di aplikasi.** Di repo AmberLauncher, buat/ubah `app/src/main/assets/compile-service.txt`, isi satu baris
   berupa alamat Worker tadi (tanpa garis miring di akhir), commit, lalu build APK seperti biasa. Tombol "Compile mod" muncul
   di layar Mod untuk instance Rust.

Pengujian pertama: kirim satu mod kecil dan lihat tab Actions di repo pembangun. Waktu build pertama paling lama karena
cache kompilasi masih kosong; sesudahnya lebih cepat (tergantung ukuran cache yang masih tersimpan, GitHub membuangnya
bila 7 hari tak dipakai atau repo melewati 10 GB).

## Batas dan perilaku

- Kirim paling banyak 8 mod, total 8 MB, hanya `.hnmod`. Batas harian: 6 compile baru per alamat dan 120 untuk semua orang
  (bisa diubah lewat variabel Worker). Permintaan yang sama dengan hasil yang sudah ada tidak dihitung.
- Build memakai profil `fast` (tanpa LTO): jauh lebih cepat dibangun, tetapi pustakanya bisa sedikit lebih lambat daripada
  mesin bawaan APK (profil `release`). Bila tak perlu mod tambahan, tak perlu compile.
- Hasil terbit sebagai Release `b-<id>` di repo pembangun dan dihapus otomatis setelah 7 hari (aplikasi menyimpan
  salinannya di HP). Hasilnya hanya berlaku untuk versi aplikasi yang sama dengan yang meminta: pembaruan aplikasi berarti
  compile ulang. Bila versi mesin di server (cabang `AMBER_REF`) sudah berbeda dari aplikasi, build ditolak dengan pesan
  jelas: perbarui aplikasi.
- Satu run bisa memakan sampai 105 menit (batas keras). Lewat dari 110 menit gateway menganggapnya gagal.

## Compile dari katalog di dalam game

Selain kartu di layar Mod, tombol Compile di katalog mesin (Mod > Compile) memakai layanan yang sama. Launcher menulis
`files/starling/native/amber-compile.txt` (baris 1: alamat gateway, baris 2: id mesin) setiap kali layar Mod dibuka; mesin
membacanya, mengirim ke `/v1/build?engine=<id>`, memantau `/v1/job/<id>`, dan mengunduh `/lib` ke `native/compiled-<job>/`.
Tanpa berkas itu (alamat gateway belum diisi) tombolnya tidak muncul. Mesin tidak pernah menghubungi server Starling atau server
buatan pemain. Gateway memakai bahasa Inggris untuk pesan galat bawaannya, dan Indonesia bila ada `?lang=id` (launcher).
`status.json` mencatat mod pemain saja, sebagai objek `{id, permissions}`.

## Keamanan (baca sebelum membuka untuk umum)

- **Mod adalah kode Rust yang berjalan di dalam game**, sama seperti bagian mesin. Aplikasi hanya mengunduh hasil untuk mod
  yang pemain itu kirim sendiri (id pekerjaan = hash isi mod + mesin, dan gateway menolak hasil yang id atau mesinnya tak
  cocok), tidak pernah "hasil orang lain". Release di repo pembangun tetap bisa dilihat publik; jangan menyuruh pemain
  mengunduh pustaka dari sana secara manual.
- **Runner.** Kode pihak ketiga hanya dijalankan di job `build`, yang tanpa izin dan tanpa rahasia. Job `publish`, satu-satunya
  yang boleh menulis Release, tidak pernah menjalankan kode mod. Mod ditolak bila memakai `build.rs`, proc-macro, `include!`,
  `env!`, `#[path]`, dependensi git/path, atau **crate yang belum ada di `Cargo.lock` mesin** (cegah crate asing berisi build
  script berbahaya). Daftar crate boleh diperluas dengan memperbarui mesin.
- **Token pekerjaan tampil di halaman run publik**, jadi laporan "membangun/gagal" dari runner hanya dipercaya untuk
  tampilan kemajuan. Selesai atau tidaknya ditentukan HANYA oleh `status.json` di Release repo pembangun (yang hanya bisa dibuat
  job `publish`), dan gateway mencocokkan id pekerjaan dan mesinnya. Penyerang yang membaca token paling banyak bisa
  menggagalkan satu pekerjaan, bukan menukar hasilnya.
- Mod dan lognya **publik** (repo pembangun publik). Beri tahu pemain di aplikasi (sudah ada di dialognya).
- Batasi `GH_TOKEN` hanya ke repo pembangun dengan izin Actions saja; jangan pernah menaruhnya di repo atau di aplikasi.

## Pengembangan

- `node --test compile-service/worker/` menjalankan uji gateway (tanpa jaringan).
- `scripts/amber-compile-job.py` bisa dicoba lokal: `split`, `check`, `engine-id`, `status`, `explain` (lihat docstring).
- Mode build: `HORIZON_ENGINE_LIB_ONLY=1 HORIZON_ENGINE_REQUIRE_MODS="id1 id2" HORIZON_ENGINE_PROFILE=fast bash scripts/build-horizon-engine.sh`
  menghasilkan `$HORIZON_ENGINE_WORK/out/libhorizon_android.so` dan `compiled.txt`.
