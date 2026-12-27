#!/usr/bin/env bash
# Membangun libltw.so (renderer LTW, "Large Thin Wrapper") untuk arm64-v8a. Hasilnya ada di
#   app/src/main/jniLibs/arm64-v8a/libltw.so
#   app/src/main/assets/licenses/ltw/            teks lisensi LGPL-3.0 dan catatan sumber
#   .ltw-installed                               penanda: commit sumber + ABI yang dipakai membangun libltw.so
# Ketiganya DISIMPAN DI REPO seperti pustaka renderer lain (libng_gl4es.so dan kawan-kawan), jadi LTW cukup dibangun
# sekali: selama penanda cocok dengan commit yang dipatok di bawah, skrip ini langsung selesai tanpa mengunduh atau
# mengompilasi apa pun. Build pertama (atau build setelah commit LTW diganti) yang membawa patch membangunnya, lalu
# skrip memasukkan hasilnya ke index git; langkah "Simpan perubahan patch ke repo" di workflow menyimpannya ke main.
#
# LTW (https://github.com/MojoLauncher/LTW, LGPL-3.0) adalah penerjemah OpenGL desktop ke OpenGL ES 3.0 yang juga
# dipakai MojoLauncher. Sumbernya sekitar 50 MB, jadi tidak disalin ke repo: skrip ini mengambil commit yang dipatok
# di bawah (diperiksa lewat hash commit-nya) lalu membangunnya dengan NDK dan CMake bawaan runner. Dipanggil otomatis
# oleh Gradle (tugas buildLtw); cara kerjanya ada di docs/ltw-renderer.md.
#
# OPSIONAL dan tidak pernah menggagalkan build: bila ada langkah yang gagal (tanpa jaringan, NDK tidak ada, kompilasi
# gagal), skrip memberi tahu alasannya (peringatan dan ringkasan run di GitHub Actions) lalu keluar dengan kode 0.
# APK tetap jadi; LTW yang sudah ada di repo tetap dipakai, atau bila belum pernah ada, aplikasi menyembunyikan
# pilihan LTW (libltw.so tidak ada).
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
  say "sudah ada (commit ${COMMIT:0:8}, $ABI): tidak perlu membangun ulang."
  exit 0
fi

# ---- Alat: git, CMake, NDK ----
command -v git > /dev/null 2>&1 || skip "git tidak ditemukan."

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
mkdir -p "$WORK" || skip "tidak bisa membuat folder kerja $WORK."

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

have_ndk() { [ -f "$SDK_ROOT/ndk/$1/build/cmake/android.toolchain.cmake" ]; }

# NDK yang dipakai proyek LTW sendiri dipasang bila belum ada, supaya hasilnya sama di setiap runner (versi NDK yang
# kebetulan terpasang di runner bisa berganti sewaktu-waktu).
if ! have_ndk "$NDK_PREFERRED"; then
  SDKM="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
  [ -x "$SDKM" ] || SDKM="$(command -v sdkmanager 2> /dev/null || true)"
  if [ -n "$SDKM" ] && [ -x "$SDKM" ]; then
    say "memasang NDK $NDK_PREFERRED ..."
    yes | "$SDKM" "ndk;$NDK_PREFERRED" > "$WORK/sdkmanager.log" 2>&1 || true
    have_ndk "$NDK_PREFERRED" || say "NDK $NDK_PREFERRED tidak berhasil dipasang ($(tail -n 1 "$WORK/sdkmanager.log" 2> /dev/null | cut -c1-160)); memakai NDK yang sudah ada."
  fi
fi

# Urutan percobaan: NDK yang dipatok dulu, lalu yang lain dari yang terbaru. Paling banyak dua percobaan supaya waktu
# build tidak membengkak bila kegagalannya bukan karena NDK.
NDK_TRY=()
if have_ndk "$NDK_PREFERRED"; then NDK_TRY+=("$NDK_PREFERRED"); fi
if [ -d "$SDK_ROOT/ndk" ]; then
  while IFS= read -r v; do
    [ -n "$v" ] && [ "$v" != "$NDK_PREFERRED" ] && have_ndk "$v" && NDK_TRY+=("$v")
  done < <(ls -1 "$SDK_ROOT/ndk" 2> /dev/null | sort -rV)
fi
[ "${#NDK_TRY[@]}" -gt 0 ] || skip "Android NDK tidak ditemukan di $SDK_ROOT/ndk dan tidak bisa dipasang."
[ "${#NDK_TRY[@]}" -le 2 ] || NDK_TRY=("${NDK_TRY[0]}" "${NDK_TRY[1]}")
say "CMake: $("$CMAKE_BIN" --version | head -n 1), NDK yang dicoba: ${NDK_TRY[*]}"

# ---- Sumber: diambil per hash commit, jadi isinya pasti sama dengan yang dipatok ----
mkdir -p "$SRC" || skip "tidak bisa membuat folder kerja $SRC."
if [ ! -d "$SRC/.git" ]; then
  git -C "$SRC" init -q || skip "git init gagal."
  git -C "$SRC" remote add origin "$LTW_REPO" || skip "git remote gagal."
fi
fetched=0
for attempt in 1 2 3; do
  if git -C "$SRC" fetch -q --depth 1 origin "$COMMIT" 2> "$WORK/fetch.log"; then fetched=1; break; fi
  say "unduh sumber gagal (percobaan $attempt/3); mengulang ..."
  sleep $((attempt * 5))
done
[ "$fetched" = 1 ] || skip "sumber LTW tidak terunduh dari $LTW_REPO (commit ${COMMIT:0:8}): $(tail -n 2 "$WORK/fetch.log" | tr '\n' ' ' | cut -c1-300). Periksa jaringan runner."
git -C "$SRC" -c advice.detachedHead=false checkout -q -f --detach FETCH_HEAD || skip "git checkout gagal."
[ "$(git -C "$SRC" rev-parse HEAD)" = "$COMMIT" ] || skip "commit yang terunduh tidak sama dengan patokan ${COMMIT:0:8}."
TINY="$SRC/ltw/src/main/tinywrapper"
[ -f "$TINY/CMakeLists.txt" ] || skip "CMakeLists.txt LTW tidak ada di $TINY (susunan folder sumber berubah?)."

# ---- Bangun ----
GEN=()
if [ -n "$NINJA_BIN" ]; then GEN=(-G Ninja "-DCMAKE_MAKE_PROGRAM=$NINJA_BIN"); fi
JOBS="$(nproc 2> /dev/null || echo 2)"

# Beberapa baris kesalahan pertama dari log $1, dijadikan satu baris pendek untuk pesan peringatan.
first_errors() {
  { grep -E 'error:|fatal error|CMake Error|undefined reference|ld(\.lld)?: error' "$1" 2> /dev/null || tail -n 5 "$1" 2> /dev/null; } \
    | head -n 6 | sed -E 's#/home/runner/work/[^/]+/[^/]+/##g' | tr '\n' ' ' | cut -c1-700
}

OUT=""
LAST_FAIL=""
USED_NDK=""
for ndk in "${NDK_TRY[@]}"; do
  ndk_home="$SDK_ROOT/ndk/$ndk"
  bdir="$BUILD-$ndk"
  rm -rf "$bdir"
  say "konfigurasi ($ABI, android-$ANDROID_API, NDK $ndk) ..."
  if ! "$CMAKE_BIN" -S "$TINY" -B "$bdir" ${GEN[@]+"${GEN[@]}"} \
    "-DCMAKE_TOOLCHAIN_FILE=$ndk_home/build/cmake/android.toolchain.cmake" \
    "-DANDROID_ABI=$ABI" "-DANDROID_PLATFORM=android-$ANDROID_API" "-DANDROID_STL=c++_static" \
    -DCMAKE_BUILD_TYPE=Release > "$WORK/configure-$ndk.log" 2>&1; then
    LAST_FAIL="konfigurasi CMake gagal dengan NDK $ndk: $(first_errors "$WORK/configure-$ndk.log")"
    say "$LAST_FAIL"
    continue
  fi
  say "kompilasi dengan NDK $ndk (bisa beberapa menit) ..."
  if ! "$CMAKE_BIN" --build "$bdir" --target ltw -j "$JOBS" > "$WORK/build-$ndk.log" 2>&1; then
    LAST_FAIL="kompilasi LTW gagal dengan NDK $ndk: $(first_errors "$WORK/build-$ndk.log")"
    say "$LAST_FAIL"
    continue
  fi
  OUT="$bdir/libltw.so"
  [ -f "$OUT" ] || OUT="$(find "$bdir" -name libltw.so -type f | head -n 1)"
  if [ -n "$OUT" ] && [ -f "$OUT" ]; then
    USED_NDK="$ndk"
    break
  fi
  OUT=""
  LAST_FAIL="libltw.so tidak dihasilkan dengan NDK $ndk."
  say "$LAST_FAIL"
done
[ -n "$OUT" ] || skip "$LAST_FAIL"
NDK_BIN="$SDK_ROOT/ndk/$USED_NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"

# ---- Pemeriksaan hasil: harus arm64 dan mengekspor pintu masuk yang dipakai jembatan GL ----
# LTW sengaja TIDAK mengekspor seluruh EGL. version.script-nya hanya membuka gl* dan egl*, dan kode egl.c / proc.c
# hanya mendefinisikan eglGetProcAddress, eglCreateContext, eglDestroyContext, eglMakeCurrent (plus glXGetProcAddress);
# fungsi EGL lain (eglGetDisplay, eglInitialize, eglChooseConfig, eglSwapBuffers, ...) diteruskan ke EGL sistem lewat
# eglGetProcAddress. Jembatan game memang mencari semua fungsi EGL lewat eglGetProcAddress milik pustaka ini, jadi
# yang wajib ada hanya pintu masuk itu. Dulu pemeriksaan ini menuntut eglGetDisplay dan kawan-kawan, sehingga setiap
# libltw.so yang berhasil dibangun ditolak dan tidak pernah masuk ke APK.
MACHINE="$(od -An -t x1 -j 18 -N 2 "$OUT" | tr -d ' \n')"
[ "$MACHINE" = "b700" ] || skip "libltw.so bukan arm64 (e_machine=$MACHINE)."
if [ -x "$NDK_BIN/llvm-nm" ]; then
  EXPORTS="$("$NDK_BIN/llvm-nm" -D --defined-only "$OUT" 2> /dev/null | awk '{print $3}')"
  say "simbol egl* yang diekspor: $(grep '^egl' <<< "$EXPORTS" | tr '\n' ' ')"
  for sym in eglGetProcAddress eglCreateContext eglMakeCurrent glGetString; do
    grep -qx "$sym" <<< "$EXPORTS" || skip "libltw.so tidak mengekspor $sym (versi LTW tidak cocok dengan jembatan GL)."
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

say "terpasang: libltw.so ($(wc -c < "$LIB_DIR/libltw.so" | tr -d '[:space:]') bita, commit ${COMMIT:0:8}, NDK $USED_NDK)."

# ---- Simpan ke repo: hanya di GitHub Actions ----
# Hasilnya dimasukkan ke index git. Langkah "Simpan perubahan patch ke repo" di workflow men-commit isi index, jadi
# libltw.so ikut tersimpan di main bila build ini membawa patch. Build berikutnya menemukan berkas dan penandanya
# sudah ada lalu melewati seluruh pembangunan di atas. Di luar GitHub Actions (build di komputer sendiri) tidak ada
# yang diubah di git.
if [ -n "${GITHUB_ACTIONS:-}" ] && git -C "$ROOT" rev-parse --git-dir > /dev/null 2>&1; then
  if git -C "$ROOT" add -f -- "${LIB_DIR#"$ROOT"/}/libltw.so" "${LICENSE_DIR#"$ROOT"/}" ".ltw-installed" > "$WORK/git-add.log" 2>&1; then
    say "hasil dicatat di index git supaya ikut tersimpan ke repo."
    if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
      {
        echo "### Renderer LTW dibangun"
        echo
        echo "libltw.so (commit LTW ${COMMIT:0:8}, NDK $USED_NDK) dibangun dan dicatat untuk disimpan ke repo. Build berikutnya memakainya langsung tanpa membangun ulang."
      } >> "$GITHUB_STEP_SUMMARY"
    fi
  else
    say "peringatan: libltw.so tidak bisa dicatat di git ($(head -n 1 "$WORK/git-add.log" | cut -c1-200)); LTW akan dibangun ulang di build berikutnya."
  fi
fi
exit 0
