#!/usr/bin/env bash
# Membangun libltw.so (renderer LTW, "Large Thin Wrapper") untuk arm64-v8a lalu menaruhnya di
#   app/src/main/jniLibs/arm64-v8a/libltw.so
#   app/src/main/assets/licenses/ltw/            teks lisensi LGPL-3.0 dan catatan sumber
# Keduanya ada di .gitignore dan tidak pernah disimpan ke repo.
#
# LTW (https://github.com/MojoLauncher/LTW, LGPL-3.0) adalah penerjemah OpenGL desktop ke OpenGL ES 3.0 yang juga
# dipakai MojoLauncher. Sumbernya sekitar 50 MB, jadi tidak disalin ke repo: skrip ini mengambil commit yang dipatok
# di bawah (diperiksa lewat hash commit-nya) lalu membangunnya dengan NDK dan CMake bawaan runner. Dipanggil otomatis
# oleh Gradle (tugas buildLtw); cara kerjanya ada di docs/ltw-renderer.md.
#
# OPSIONAL dan tidak pernah menggagalkan build: bila ada langkah yang gagal (tanpa jaringan, NDK tidak ada, kompilasi
# gagal), skrip memberi tahu alasannya lalu keluar dengan kode 0. APK tetap jadi, hanya tanpa pilihan renderer LTW
# (aplikasi menyembunyikan LTW bila libltw.so tidak ada).
#
# Variabel lingkungan:
#   LTW=off          lewati sama sekali (build tanpa jaringan)
#   LTW_COMMIT       ganti commit sumber (40 digit); bawaannya yang dipatok di bawah
#   ANDROID_HOME     lokasi Android SDK (bawaan: /usr/local/lib/android/sdk di runner GitHub)
#
# Pemakaian:
#   scripts/build-ltw.sh           bangun dan pasang (dilewati bila sudah terpasang untuk commit yang sama)
#   scripts/build-ltw.sh --force   bangun ulang walau sudah terpasang
#   scripts/build-ltw.sh --remove  hapus berkas LTW yang pernah dipasang

set -uo pipefail

# ---- Patokan sumber: naikkan versinya dengan mengganti commit ini (lalu uji LTW di HP). ----
LTW_REPO="https://github.com/MojoLauncher/LTW.git"
LTW_DEFAULT_COMMIT="0d2adfb90f25dba459f6281c0170df09b4f49e8f"
# NDK yang dipakai proyek LTW sendiri; bila tidak terpasang dipakai NDK terbaru yang ada di SDK.
NDK_PREFERRED="28.2.13676358"
ANDROID_API="26"
ABI="arm64-v8a"

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MAIN="$ROOT/app/src/main"
LIB_DIR="$MAIN/jniLibs/$ABI"
LICENSE_DIR="$MAIN/assets/licenses/ltw"
STAMP="$ROOT/.ltw-installed"
WORK="$ROOT/app/build/ltw"
SRC="$WORK/src"
BUILD="$WORK/build-$ABI"
COMMIT="${LTW_COMMIT:-$LTW_DEFAULT_COMMIT}"

say() { echo "LTW: $*"; }

# Berhenti tanpa menggagalkan build. Di GitHub Actions pesannya juga muncul sebagai peringatan dan di ringkasan run.
skip() {
  echo "LTW: $*" >&2
  if [ -n "${GITHUB_ACTIONS:-}" ]; then
    echo "::warning title=Renderer LTW tidak dipasang::$(printf '%s' "$*" | tr '\n' ' ')"
  fi
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    {
      echo "### Renderer LTW tidak dipasang"
      echo
      printf '%s\n' "$*"
    } >> "$GITHUB_STEP_SUMMARY"
  fi
  exit 0
}

remove_installed() {
  rm -f "$LIB_DIR/libltw.so" "$STAMP"
  rm -rf "$LICENSE_DIR"
}

FORCE=0
case "${1:-}" in
  --force) FORCE=1 ;;
  --remove) remove_installed; say "berkas dihapus."; exit 0 ;;
  "") ;;
  *) echo "Pemakaian: scripts/build-ltw.sh [--force|--remove]" >&2; exit 2 ;;
esac

if [ "${LTW:-}" = "off" ]; then
  say "dilewati (LTW=off)."
  exit 0
fi

if ! printf '%s' "$COMMIT" | grep -Eq '^[0-9a-f]{40}$'; then
  skip "LTW_COMMIT harus 40 digit heksadesimal huruf kecil, bukan '$COMMIT'."
fi

STAMP_VALUE="$COMMIT $ABI"
if [ "$FORCE" = 0 ] && [ -f "$LIB_DIR/libltw.so" ] && [ -f "$STAMP" ] && [ "$(cat "$STAMP" 2> /dev/null)" = "$STAMP_VALUE" ]; then
  say "sudah terpasang (${COMMIT:0:8}, $ABI)."
  exit 0
fi

# ---- Alat: git, CMake, NDK ----
command -v git > /dev/null 2>&1 || skip "git tidak ditemukan."

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"

# Versi terbaru dari daftar folder di $1/<versi> (urut versi, bukan urut huruf).
newest_dir() {
  local base="$1" d
  [ -d "$base" ] || return 0
  d="$(ls -1 "$base" 2> /dev/null | sort -V | tail -n 1)"
  [ -n "$d" ] && echo "$base/$d"
  return 0
}

CMAKE_BIN=""
NINJA_BIN=""
if command -v cmake > /dev/null 2>&1; then CMAKE_BIN="$(command -v cmake)"; fi
if command -v ninja > /dev/null 2>&1; then NINJA_BIN="$(command -v ninja)"; fi
SDK_CMAKE_DIR="$(newest_dir "$SDK_ROOT/cmake")"
if [ -n "$SDK_CMAKE_DIR" ]; then
  [ -z "$CMAKE_BIN" ] && [ -x "$SDK_CMAKE_DIR/bin/cmake" ] && CMAKE_BIN="$SDK_CMAKE_DIR/bin/cmake"
  [ -z "$NINJA_BIN" ] && [ -x "$SDK_CMAKE_DIR/bin/ninja" ] && NINJA_BIN="$SDK_CMAKE_DIR/bin/ninja"
fi
[ -n "$CMAKE_BIN" ] || skip "CMake tidak ditemukan (tidak ada di PATH maupun di $SDK_ROOT/cmake)."

NDK_HOME=""
if [ -d "$SDK_ROOT/ndk/$NDK_PREFERRED" ]; then
  NDK_HOME="$SDK_ROOT/ndk/$NDK_PREFERRED"
else
  NDK_HOME="$(newest_dir "$SDK_ROOT/ndk")"
fi
if [ -z "$NDK_HOME" ] || [ ! -f "$NDK_HOME/build/cmake/android.toolchain.cmake" ]; then
  SDKM="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
  if [ -x "$SDKM" ]; then
    say "memasang NDK $NDK_PREFERRED ..."
    yes | "$SDKM" "ndk;$NDK_PREFERRED" > /dev/null 2>&1 || true
  fi
  NDK_HOME="$(newest_dir "$SDK_ROOT/ndk")"
fi
[ -n "$NDK_HOME" ] && [ -f "$NDK_HOME/build/cmake/android.toolchain.cmake" ] || skip "Android NDK tidak ditemukan di $SDK_ROOT/ndk dan tidak bisa dipasang."
NDK_BIN="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
say "NDK: $(basename "$NDK_HOME"), CMake: $("$CMAKE_BIN" --version | head -n 1)"

# ---- Sumber: diambil per hash commit, jadi isinya pasti sama dengan yang dipatok ----
mkdir -p "$SRC" || skip "tidak bisa membuat folder kerja $SRC."
if [ ! -d "$SRC/.git" ]; then
  git -C "$SRC" init -q || skip "git init gagal."
  git -C "$SRC" remote add origin "$LTW_REPO" || skip "git remote gagal."
fi
git -C "$SRC" fetch -q --depth 1 origin "$COMMIT" || skip "sumber LTW tidak terunduh dari $LTW_REPO (commit ${COMMIT:0:8}). Periksa jaringan runner."
git -C "$SRC" -c advice.detachedHead=false checkout -q -f --detach FETCH_HEAD || skip "git checkout gagal."
[ "$(git -C "$SRC" rev-parse HEAD)" = "$COMMIT" ] || skip "commit yang terunduh tidak sama dengan patokan ${COMMIT:0:8}."
TINY="$SRC/ltw/src/main/tinywrapper"
[ -f "$TINY/CMakeLists.txt" ] || skip "CMakeLists.txt LTW tidak ada di $TINY (susunan folder sumber berubah?)."

# ---- Bangun ----
rm -rf "$BUILD"
GEN=()
if [ -n "$NINJA_BIN" ]; then GEN=(-G Ninja "-DCMAKE_MAKE_PROGRAM=$NINJA_BIN"); fi
JOBS="$(nproc 2> /dev/null || echo 2)"

say "konfigurasi ($ABI, android-$ANDROID_API) ..."
"$CMAKE_BIN" -S "$TINY" -B "$BUILD" ${GEN[@]+"${GEN[@]}"} \
  "-DCMAKE_TOOLCHAIN_FILE=$NDK_HOME/build/cmake/android.toolchain.cmake" \
  "-DANDROID_ABI=$ABI" "-DANDROID_PLATFORM=android-$ANDROID_API" "-DANDROID_STL=c++_static" \
  -DCMAKE_BUILD_TYPE=Release > "$WORK/configure.log" 2>&1 \
  || { tail -n 25 "$WORK/configure.log" >&2; skip "konfigurasi CMake gagal (log: app/build/ltw/configure.log)."; }

say "kompilasi (bisa beberapa menit) ..."
"$CMAKE_BIN" --build "$BUILD" --target ltw -j "$JOBS" > "$WORK/build.log" 2>&1 \
  || { grep -E 'error|Error' "$WORK/build.log" | head -n 20 >&2; skip "kompilasi LTW gagal (log: app/build/ltw/build.log)."; }

OUT="$BUILD/libltw.so"
[ -f "$OUT" ] || OUT="$(find "$BUILD" -name libltw.so -type f | head -n 1)"
[ -n "$OUT" ] && [ -f "$OUT" ] || skip "libltw.so tidak dihasilkan."

# ---- Pemeriksaan hasil: harus arm64 dan mengekspor fungsi EGL yang dibutuhkan jembatan GL ----
MACHINE="$(od -An -t x1 -j 18 -N 2 "$OUT" | tr -d ' \n')"
[ "$MACHINE" = "b700" ] || skip "libltw.so bukan arm64 (e_machine=$MACHINE)."
if [ -x "$NDK_BIN/llvm-nm" ]; then
  EXPORTS="$("$NDK_BIN/llvm-nm" -D --defined-only "$OUT" 2> /dev/null | awk '{print $3}')"
  for sym in eglGetProcAddress eglGetDisplay eglInitialize eglChooseConfig eglCreateContext eglMakeCurrent eglSwapBuffers; do
    printf '%s\n' "$EXPORTS" | grep -qx "$sym" || skip "libltw.so tidak mengekspor $sym (versi LTW tidak cocok dengan jembatan GL)."
  done
fi
if [ -x "$NDK_BIN/llvm-readelf" ]; then
  say "bergantung pada: $("$NDK_BIN/llvm-readelf" -d "$OUT" 2> /dev/null | grep NEEDED | sed -E 's/.*\[(.*)\]/\1/' | tr '\n' ' ')"
fi

# ---- Pasang ----
mkdir -p "$LIB_DIR" "$LICENSE_DIR" || skip "tidak bisa membuat folder tujuan."
cp "$OUT" "$LIB_DIR/libltw.so" || skip "gagal menyalin libltw.so ke $LIB_DIR."
if [ -x "$NDK_BIN/llvm-strip" ]; then "$NDK_BIN/llvm-strip" --strip-unneeded "$LIB_DIR/libltw.so" > /dev/null 2>&1 || true; fi
cp "$SRC/LICENSE" "$LICENSE_DIR/LICENSE" 2> /dev/null || true
{
  echo "LTW (Large Thin Wrapper), berlisensi LGPL-3.0 (teks lengkap: LICENSE di folder ini)."
  echo "Hak cipta (c) 2025 artDev, SerpentSpirale, CADIndie."
  echo "Sumber: ${LTW_REPO%.git}"
  echo "Commit: $COMMIT"
  echo "Pustaka ini (libltw.so) dibangun tanpa perubahan dari commit itu dan dimuat sebagai pustaka terpisah, sehingga"
  echo "bisa diganti dengan versi lain yang dibangun dari sumber yang sama."
} > "$LICENSE_DIR/NOTICE.txt"
printf '%s' "$STAMP_VALUE" > "$STAMP"

say "terpasang: libltw.so ($(wc -c < "$LIB_DIR/libltw.so" | tr -d '[:space:]') bita, commit ${COMMIT:0:8})."
exit 0
