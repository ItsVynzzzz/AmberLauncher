# Renderer LTW

LTW ("Large Thin Wrapper", https://github.com/MojoLauncher/LTW, LGPL-3.0, dipakai juga oleh MojoLauncher) menerjemahkan OpenGL desktop ke OpenGL ES 3.0. Tidak butuh Vulkan, jadi HP tanpa Vulkan bisa memainkan Minecraft 26.x lewat backend OpenGL. Tampil di Pengaturan > Game > Grafis sebagai **LTW (OpenGL ES 3)**.

## Cara kerja

- LTW dibangun **sekali**, lalu `libltw.so` disimpan di repo seperti pustaka renderer lain (`libng_gl4es.so`, `libgl4es_114.so`, dan seterusnya). Build berikutnya memakainya langsung: tidak ada unduhan dan tidak ada kompilasi, jadi update biasa tidak jadi lebih lama.
- Yang disimpan di repo: `app/src/main/jniLibs/arm64-v8a/libltw.so`, teks lisensi dan catatan sumber (`app/src/main/assets/licenses/ltw/`), dan penanda `.ltw-installed` (isinya commit LTW dan ABI yang dipakai membangun pustaka itu).
- `scripts/build-ltw.sh` hanya bekerja bila `libltw.so` belum ada atau penandanya tidak cocok dengan `LTW_DEFAULT_COMMIT` di skrip itu. Saat bekerja, ia mengambil commit yang dipatok (diperiksa lewat hash commit-nya) dari GitHub, membangunnya dengan NDK dan CMake bawaan runner, lalu memasukkan hasilnya ke index git. Langkah "Simpan perubahan patch ke repo" di workflow men-commit isi index, jadi pustakanya tersimpan ke `main` bersama patch yang sedang dibangun. (Build tanpa patch, mis. dijalankan manual, tetap membangun tetapi tidak menyimpan; build bernomor patch berikutnya yang menyimpannya.)
- NDK: skrip memakai NDK yang sama dengan proyek LTW (`NDK_PREFERRED`) dan memasangnya lewat `sdkmanager` bila belum ada di runner. Bila kompilasi gagal, dicoba sekali lagi dengan NDK lain yang terpasang. Sumber diunduh dengan tiga kali percobaan.
- Gradle memanggil skrip itu otomatis (tugas `buildLtw`, sebelum `preBuild`).
- Tidak pernah menggagalkan build: bila ada langkah yang gagal (tanpa jaringan, NDK tidak ada, kompilasi gagal), skrip menulis alasannya di log dan di ringkasan run (peringatan "Renderer LTW tidak dipasang", lengkap dengan baris kesalahan pertama), lalu APK tetap jadi. Aplikasi menyembunyikan LTW dari daftar bila `libltw.so` tidak ada di APK (`NuxRendererRegistry.detectBundledRenderers`).
- Skrip memeriksa hasil bangunnya: harus arm64 dan mengekspor pintu masuk yang dipakai jembatan GL (`eglGetProcAddress`, `eglCreateContext`, `eglMakeCurrent`, `glGetString`). LTW memang hanya mengekspor empat fungsi EGL (`eglGetProcAddress`, `eglCreateContext`, `eglDestroyContext`, `eglMakeCurrent`); sisanya (`eglGetDisplay`, `eglSwapBuffers`, dan seterusnya) diteruskan ke EGL sistem lewat `eglGetProcAddress`, jadi jangan menuntut simbol itu di pemeriksaan ini. Pemeriksaan versi lama menuntutnya, sehingga setiap `libltw.so` yang sudah berhasil dibangun ditolak dan LTW tidak pernah masuk ke APK.
- Cara memastikan LTW ikut: buka ringkasan run di GitHub Actions. Bila ada kotak "Renderer LTW dibangun", pustakanya sudah masuk APK dan akan disimpan ke `main` oleh langkah "Simpan perubahan patch ke repo" (cek `app/src/main/jniLibs/arm64-v8a/libltw.so` dan `.ltw-installed`). Bila ada peringatan "Renderer LTW tidak dipasang", alasannya tertulis di sana.
- Hanya APK 64-bit (arm64-v8a). Build 32-bit tidak membawa LTW dan tidak menampilkannya.
- `LTW=off` melewati langkah ini (build tanpa jaringan). `scripts/build-ltw.sh --force` membangun ulang, `--remove` menghapus hasilnya.

## Penyambungan ke game

Sama seperti renderer EGL lain (mis. MobileGlues): `rendererId = opengles3`, `libltw.so` menggantikan `libEGL.so` lewat `POJAVEXEC_EGL` (dan `SDL_EGL_LIBRARY`), dan `LIBGL_ES=3`. `LIBGL_EGL` sengaja tidak diisi: itu EGL milik sistem yang dibungkus LTW (bawaannya `libEGL.so`); mengisinya dengan `libltw.so` membuat LTW memuat dirinya sendiri.

- `LIBGL_NOERROR=1` untuk kecepatan, kecuali Minecraft 26.x yang memeriksa `glGetError` (`GlErrorPolicy`): di sana dimatikan seperti untuk renderer lain.
- Minecraft 26.x yang belum punya `preferredGraphicsBackend` di `options.txt` diisi `"opengl"` saat memakai LTW (dari 26.4 Vulkan jadi bawaan game, dan di HP tanpa Vulkan game gagal dimulai). Nilai yang sudah ada tidak pernah diubah.
- Urutan mode Otomatis untuk Minecraft 1.17 ke atas: plugin MobileGlues dari APK (bila terpasang dan mendukung versinya), lalu LTW bila Minecraft lebih baru dari batas Krypton (`26.3-snapshot-4`), lalu Krypton, lalu GL4ES. Minecraft di bawah 1.17 memakai GL4ES.
- Pemulihan crash grafis (`CrashRecovery`) menambahkan LTW ke urutan MobileGlues (plugin APK, bila terpasang), Krypton, LTW, GL4ES.

## Menaikkan versi LTW

1. Ganti `LTW_DEFAULT_COMMIT` di `scripts/build-ltw.sh` dengan commit baru (40 digit). Jangan memakai nama cabang. Build patch berikutnya membangun ulang `libltw.so` dan menyimpannya ke repo bersama penanda baru.
2. Bila susunan folder sumber berubah (`ltw/src/main/tinywrapper/CMakeLists.txt`), sesuaikan skrip.
3. Uji di HP: Minecraft 1.21.x dan 26.x dengan renderer LTW, termasuk dengan shader.

## Lisensi

LTW berlisensi LGPL-3.0 dan dimuat sebagai pustaka terpisah tanpa perubahan, jadi bisa diganti dengan versi lain dari sumber yang sama. Kredit tampil di Pengaturan > Tentang, dan teks lisensi serta catatan sumber (repo dan commit) ikut di APK di `assets/licenses/ltw/`. Cocok dengan GPL-3.0 launcher ini.

## Yang belum teruji

Dibuat tanpa bisa menjalankan game di HP tanpa Vulkan. Yang belum terbukti: LTW stabil di Minecraft 26.3 ke atas, kecepatannya dibanding Krypton di HP yang punya Vulkan, dan perilaku di GPU Mali dan PowerVR.
