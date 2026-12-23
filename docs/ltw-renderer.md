# Renderer LTW

LTW ("Large Thin Wrapper", https://github.com/MojoLauncher/LTW, LGPL-3.0, dipakai juga oleh MojoLauncher) menerjemahkan OpenGL desktop ke OpenGL ES 3.0. Tidak butuh Vulkan, jadi HP tanpa Vulkan bisa memainkan Minecraft 26.x lewat backend OpenGL. Tampil di Pengaturan > Game > Grafis sebagai **LTW (OpenGL ES 3)**.

## Cara kerja

- Sumber LTW sekitar 50 MB, jadi tidak ada di repo. `scripts/build-ltw.sh` mengambil commit yang dipatok (`LTW_DEFAULT_COMMIT` di skrip itu, diperiksa lewat hash commit-nya) dari GitHub, lalu membangunnya dengan NDK dan CMake bawaan runner menjadi `app/src/main/jniLibs/arm64-v8a/libltw.so`.
- Gradle memanggil skrip itu otomatis (tugas `buildLtw`, sebelum `preBuild`). Pustakanya, teks lisensinya (`app/src/main/assets/licenses/ltw/`), dan penanda `.ltw-installed` ada di `.gitignore`.
- Tidak pernah menggagalkan build: bila ada langkah yang gagal (tanpa jaringan, NDK tidak ada, kompilasi gagal), skrip menulis alasannya di log dan di ringkasan run (peringatan "Renderer LTW tidak dipasang"), lalu APK tetap jadi tanpa LTW. Aplikasi menyembunyikan LTW dari daftar bila `libltw.so` tidak ada di APK (`NuxRendererRegistry.detectBundledRenderers`).
- Skrip memeriksa hasil bangunnya: harus arm64 dan mengekspor fungsi EGL yang dibutuhkan jembatan GL (`eglGetProcAddress`, `eglGetDisplay`, dan seterusnya).
- Hanya APK 64-bit (arm64-v8a). Build 32-bit tidak membawa LTW dan tidak menampilkannya.
- `LTW=off` melewati langkah ini (build tanpa jaringan). `scripts/build-ltw.sh --force` membangun ulang, `--remove` menghapus hasilnya.

## Penyambungan ke game

Sama seperti MobileGlues: `rendererId = opengles3`, `libltw.so` menggantikan `libEGL.so` lewat `POJAVEXEC_EGL` (dan `SDL_EGL_LIBRARY`), dan `LIBGL_ES=3`. `LIBGL_EGL` sengaja tidak diisi: itu EGL milik sistem yang dibungkus LTW (bawaannya `libEGL.so`); mengisinya dengan `libltw.so` membuat LTW memuat dirinya sendiri.

- `LIBGL_NOERROR=1` untuk kecepatan, kecuali Minecraft 26.x yang memeriksa `glGetError` (`GlErrorPolicy`): di sana dimatikan seperti untuk renderer lain.
- Minecraft 26.x yang belum punya `preferredGraphicsBackend` di `options.txt` diisi `"opengl"` saat memakai LTW (dari 26.4 Vulkan jadi bawaan game, dan di HP tanpa Vulkan game gagal dimulai). Nilai yang sudah ada tidak pernah diubah.
- Mode Otomatis memakai LTW untuk Minecraft yang lebih baru dari batas Krypton (`26.3-snapshot-4`) bila `libltw.so` ada. Untuk versi lain pilihan Otomatis tidak berubah.
- Pemulihan crash grafis (`CrashRecovery`) menambahkan LTW ke urutan Krypton, MobileGlues, LTW, GL4ES.

## Menaikkan versi LTW

1. Ganti `LTW_DEFAULT_COMMIT` di `scripts/build-ltw.sh` dengan commit baru (40 digit). Jangan memakai nama cabang.
2. Bila susunan folder sumber berubah (`ltw/src/main/tinywrapper/CMakeLists.txt`), sesuaikan skrip.
3. Uji di HP: Minecraft 1.21.x dan 26.x dengan renderer LTW, termasuk dengan shader.

## Lisensi

LTW berlisensi LGPL-3.0 dan dimuat sebagai pustaka terpisah tanpa perubahan, jadi bisa diganti dengan versi lain dari sumber yang sama. Kredit tampil di Pengaturan > Tentang, dan teks lisensi serta catatan sumber (repo dan commit) ikut di APK di `assets/licenses/ltw/`. Cocok dengan GPL-3.0 launcher ini.

## Yang belum teruji

Dibuat tanpa bisa menjalankan game di HP tanpa Vulkan. Yang belum terbukti: LTW stabil di Minecraft 26.3 ke atas, kecepatannya dibanding Krypton di HP yang punya Vulkan, dan perilaku di GPU Mali dan PowerVR.
