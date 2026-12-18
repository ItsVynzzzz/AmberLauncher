#!/usr/bin/env bash
# Mengompilasi mesin Rust Amber dari SUMBER untuk Android arm64, memasukkan mod native ke dalam pustakanya, lalu
# (opsional) menerbitkannya sebagai Release di repo ini. Dijalankan job mesin workflow "Build APK" (atau workflow manual
# "Bangun mesin Rust") di GitHub Actions; build APK hanya mengambil hasilnya (scripts/fetch-horizon-engine.sh).
#
# Sumbernya Starling resmi (starling-client/starling, berbasis Sunrise) yang dipatok di horizon-engine.properties.
# Pustaka dibangun lewat fungsi milik sumber sendiri (packaging/android/build_apk.py: build_library, build_launchers,
# build_adrenotools, assets), jadi flag build-nya selalu sama dengan yang dipakai proyek sumber. Yang ditambahkan di sini:
# patch Amber, paket berkas, dan Release.
#
# Konfigurasi (variabel lingkungan HORIZON_ENGINE_* menang atasnya): source_repo, commit, profile (release | fast),
# patch_set, native_mods, revision, ndk, release_repo.
# Lainnya: HORIZON_ENGINE_WORK (folder kerja), HORIZON_ENGINE_JDK (JDK 25), HORIZON_ENGINE_JOBS (batas proses cargo),
# HORIZON_ENGINE_FORCE=true (sama dengan --force).
#
# Mod native: bila gagal, mod yang disebut di galat dibuang dan dicoba lagi; bila tetap gagal, mesin terbit tanpa mod.
# Log tahap mod selalu ikut di Release sebagai mod-log.txt. Bila seluruh build gagal saat --publish, ujung lognya
# diterbitkan di pra-rilis "rust-engine-log" supaya bisa dibaca tanpa membuka halaman run.
#
# Pemakaian:
#   scripts/build-horizon-engine.sh [--publish] [--force] [--src FOLDER] [--work FOLDER]
#   scripts/build-horizon-engine.sh --print-tag

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE_NAME=starling # bentuk sumbernya (nama internal, tidak tampil di aplikasi)
CONFIG="${HORIZON_ENGINE_CONFIG:-$ROOT/horizon-engine.properties}"
BUNDLE_NAME="rust-engine-arm64-v8a.zip"
BUNDLE_NAME32="rust-engine-armeabi-v7a.zip"

prop() {
  [ -f "$CONFIG" ] || return 0
  { tr -d '\r' < "$CONFIG" | grep -E "^[[:space:]]*$1[[:space:]]*=" || true; } \
    | tail -n 1 | sed -E 's/^[^=]*=[[:space:]]*//; s/[[:space:]]+$//'
}

die() { echo "build-horizon-engine: $*" >&2; exit 1; }

PUBLISH=0
FORCE=0
PRINT_TAG=0
[ "${HORIZON_ENGINE_FORCE:-}" = "true" ] && FORCE=1
SRC_ARG=""
WORK="${HORIZON_ENGINE_WORK:-}"
while [ $# -gt 0 ]; do
  case "$1" in
    --publish) PUBLISH=1; shift ;;
    --force) FORCE=1; shift ;;
    --print-tag) PRINT_TAG=1; shift ;;
    --src | --work)
      [ $# -ge 2 ] || { echo "$1 butuh nilai." >&2; exit 1; }
      if [ "$1" = "--src" ]; then SRC_ARG="$2"; else WORK="$2"; fi
      shift 2
      ;;
    -h | --help)
      awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
      exit 0
      ;;
    *) echo "Argumen tidak dikenal: $1" >&2; exit 1 ;;
  esac
done


REPO="${HORIZON_ENGINE_SOURCE_REPO:-$(prop source_repo)}"
COMMIT="${HORIZON_ENGINE_COMMIT:-$(prop commit)}"
COMMIT="$(printf '%s' "$COMMIT" | tr 'A-F' 'a-f' | tr -d '[:space:]')"
PROFILE="${HORIZON_ENGINE_PROFILE:-$(prop profile)}"
PROFILE="${PROFILE:-release}"
PATCH_SET="${HORIZON_ENGINE_PATCH_SET-$(prop patch_set)}"
PATCH_SET="$(printf '%s' "$PATCH_SET" | tr 'A-Z' 'a-z' | tr -d '[:space:]')"
NDK_VERSION="$(prop ndk)"
NDK_VERSION="${NDK_VERSION:-28.2.13676358}"

# Starling: mod native (id folder di native-mods/ pada sumber) yang dikompilasi ke dalam pustaka mesin oleh build ini,
# disisipkan oleh scripts/amber-mixins.py (docs/rust-engine.md). Dipisah spasi atau koma. Kosong =
# pustaka tanpa mod. Tanpa ini mod bawaan Starling tidak ada di pustakanya: build_apk.py hanya menjalankan `cargo ndk`.
NATIVE_MODS=""
if [ "$ENGINE_NAME" = starling ]; then
  # Mesin berbasis Sunrise tidak menyisipkan mod ke pustaka saat build: mod .smod dipasang dari dalam game. native_mods
  # hanya dibaca bila diisi (bawaan kosong).
  NATIVE_MODS="${HORIZON_ENGINE_NATIVE_MODS-$(prop native_mods)}"
  NATIVE_MODS="$(printf '%s' "$NATIVE_MODS" | tr 'A-Z,' 'a-z ' | tr -s '[:space:]' ' ' | sed -E 's/^ +//; s/ +$//')"
  NATIVE_RE='^[a-z0-9_]{1,64}( [a-z0-9_]{1,64})*$'
  [[ -z $NATIVE_MODS || $NATIVE_MODS =~ $NATIVE_RE ]] \
    || die "native_mods hanya boleh berisi id (huruf kecil, angka, garis bawah) dipisah spasi atau koma."
  NATIVE_MODS="$(printf '%s\n' $NATIVE_MODS | sort -u | tr '\n' ' ' | sed 's/ $//')"
fi

# Mod komunitas (community-mods/*.hnmod, hanya Starling): ikut dikompilasi, dan isinya ikut tanda Release.
# Format .hnmod tidak jalan lagi di Starling berbasis Sunrise, jadi mod komunitas tidak ikut dikompilasi.
COMMUNITY_FILES=()

# 8 digit pertama hash isi perubahan Amber di folder $1 (nama dan isi tiap .diff, urut nama). HARUS sama dengan
# patch_hash() di scripts/fetch-horizon-engine.sh.
patch_hash() {
  (
    cd "$1"
    export LC_ALL=C
    shopt -s nullglob
    for f in *.diff; do
      printf '%s\n' "$f"
      cat "$f"
    done
  ) | sha256sum | cut -c1-8
}

# Mengisi PATCH_DIR, PATCH_HASH, dan TAG dari konfigurasi sekarang.
engine_tag() {
  PATCH_DIR="" PATCH_HASH=""
  if [ -n "$PATCH_SET" ]; then
    PATCH_DIR="$ROOT/third_party/horizon-patches/$PATCH_SET"
    ls "$PATCH_DIR"/*.diff > /dev/null 2>&1 \
      || die "patch_set=$PATCH_SET tidak punya berkas .diff di third_party/horizon-patches/$PATCH_SET/."
    PATCH_HASH="$(patch_hash "$PATCH_DIR")"
  fi
  TAG="rust-engine-${COMMIT:0:12}${PATCH_SET:+-$PATCH_SET-$PATCH_HASH}"
  [ "$PROFILE" = "release" ] || TAG="$TAG-$PROFILE"
  # Nomor revisi (hanya Starling): dinaikkan bila skrip build berubah tanpa mengubah commit atau patch, supaya mesin
  # dibangun ulang otomatis.
  REVISION="$(prop revision)"
  [ -z "$REVISION" ] || TAG="$TAG-r$REVISION"
  # Daftar mod native (hanya Starling) ikut tanda: mengubahnya berarti mesin baru.
  [ -z "$NATIVE_MODS" ] || TAG="$TAG-m$(printf '%s' "$NATIVE_MODS" | sha256sum | cut -c1-6)"
  # Menambah, mengganti, atau menghapus .hnmod komunitas juga berarti mesin baru.
  if [ "${#COMMUNITY_FILES[@]}" -gt 0 ]; then
    TAG="$TAG-c$(cd "$ROOT/community-mods" && export LC_ALL=C && sha256sum -- *.hnmod | sha256sum | cut -c1-6)"
  fi
}

# --print-tag: hanya cetak tanda Release, tanpa membuat folder, mengunduh, atau membangun apa pun.
if [ "$PRINT_TAG" = 1 ]; then
  [[ $COMMIT =~ ^[0-9a-f]{40}$ ]] || die "commit harus 40 digit heksadesimal (isi commit= di horizon-engine.properties)."
  case "$PROFILE" in release | fast) ;; *) die "profile harus release atau fast." ;; esac
  [[ -z $PATCH_SET || $PATCH_SET =~ ^[a-z0-9]{1,20}$ ]] || die "patch_set hanya boleh huruf kecil dan angka (paling banyak 20 karakter)."
  engine_tag
  echo "$TAG"
  exit 0
fi

[ -n "$WORK" ] || WORK="${RUNNER_TEMP:-/tmp}/horizon-engine"
mkdir -p "$WORK"
WORK="$(cd "$WORK" && pwd)"
LOGDIR="$WORK/logs"
OUT="$WORK/out"
rm -rf "$LOGDIR" "$OUT"
mkdir -p "$LOGDIR" "$OUT"

# ---- Pencatat tahap dan ringkasan ----
PHASE="persiapan"
PHASE_SLUG="00-persiapan"
PHASE_START=$SECONDS
PHASE_LOG="$LOGDIR/$PHASE_SLUG.log"
: > "$PHASE_LOG"
TIMES=()
IN_GROUP=0
STARTED=$SECONDS

# Selalu menghabiskan masukannya (tanpa GitHub Actions dibuang), supaya pipa di depannya tidak kena SIGPIPE.
summary() { if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then cat >> "$GITHUB_STEP_SUMMARY"; else cat > /dev/null; fi; }

end_phase() {
  TIMES+=("$PHASE|$((SECONDS - PHASE_START))")
  if [ "$IN_GROUP" = 1 ] && [ -n "${GITHUB_ACTIONS:-}" ]; then echo "::endgroup::"; fi
  IN_GROUP=0
}

# Memulai tahap baru: $1 nomor-nama (untuk berkas log), $2 judul.
phase() {
  end_phase
  PHASE_SLUG="$1"
  PHASE="$2"
  PHASE_START=$SECONDS
  PHASE_LOG="$LOGDIR/$PHASE_SLUG.log"
  : > "$PHASE_LOG"
  [ -z "${GITHUB_ACTIONS:-}" ] || echo "::group::$PHASE"
  IN_GROUP=1
  echo "== $PHASE =="
}

# Menjalankan perintah dan mencatat keluarannya ke log tahap ini (juga tampil di layar).
logged() {
  "$@" 2>&1 | tee -a "$PHASE_LOG"
}

fmt_time() { printf '%dm%02ds' $(($1 / 60)) $(($1 % 60)); }

on_exit() {
  local rc=$?
  [ "$rc" -ne 0 ] || return 0
  [ "$IN_GROUP" = 1 ] && [ -n "${GITHUB_ACTIONS:-}" ] && echo "::endgroup::"
  local tail_text errors
  tail_text="$(sed -E 's/\x1b\[[0-9;]*[A-Za-z]//g' "$PHASE_LOG" 2> /dev/null | tail -n 60 || true)"
  errors="$(sed -E 's/\x1b\[[0-9;]*[A-Za-z]//g' "$PHASE_LOG" 2> /dev/null | grep -E '^(error|Error|ERROR)|panicked|No such file|not found' | head -n 15 || true)"
  echo "::error title=Mesin Rust gagal dibangun::Berhenti di tahap: $PHASE (kode $rc). Ujung lognya ada di ringkasan run."
  {
    echo "### Mesin Rust GAGAL dibangun"
    echo
    echo "- Tahap: **$PHASE** (kode keluar $rc), setelah $(fmt_time $((SECONDS - STARTED)))"
    echo "- Commit sumber: \`${COMMIT:0:12}\` ($PROFILE)${PATCH_SET:+, perubahan Amber: $PATCH_SET}"
    if [ -n "$errors" ]; then
      echo
      echo "Baris galat:"
      echo
      echo '```'
      printf '%s\n' "$errors"
      echo '```'
    fi
    echo
    echo "Ujung log tahap ini (60 baris terakhir):"
    echo
    echo '```'
    printf '%s\n' "$tail_text"
    echo '```'
  } | summary
  # Ujung log juga diterbitkan sebagai berkas, supaya bisa dibaca tanpa halaman run GitHub.
  if [ "$PUBLISH" = 1 ] && command -v gh > /dev/null 2>&1; then
    {
      echo "Tahap: $PHASE (kode $rc). Tag mesin: ${TAG:-?}"
      echo
      printf '%s\n' "$errors"
      echo
      sed -E 's/\x1b\[[0-9;]*[A-Za-z]//g' "$PHASE_LOG" 2> /dev/null | tail -n 400
    } > "$WORK/engine-error.txt" || true
    gh release delete rust-engine-log --cleanup-tag --yes > /dev/null 2>&1 || true
    gh release create rust-engine-log "$WORK/engine-error.txt" --prerelease \
      --target "${GITHUB_SHA:-$(git -C "$ROOT" rev-parse HEAD)}" --title "Log gagal mesin Rust" \
      --notes "Log build mesin Rust yang gagal (bukan rilis aplikasi)." > /dev/null 2>&1 || true
  fi
}
trap on_exit EXIT


# ---- Pemeriksaan konfigurasi ----
[ -n "$REPO" ] || die "source_repo belum diisi di horizon-engine.properties."
case "$REPO" in https://*) ;; *) die "source_repo harus diawali https://" ;; esac
[[ $COMMIT =~ ^[0-9a-f]{40}$ ]] || die "commit harus 40 digit heksadesimal (isi commit= di horizon-engine.properties)."
case "$PROFILE" in release | fast) ;; *) die "profile harus release atau fast." ;; esac
[[ -z $PATCH_SET || $PATCH_SET =~ ^[a-z0-9]{1,20}$ ]] || die "patch_set hanya boleh huruf kecil dan angka (paling banyak 20 karakter)."
[ "$(uname -s)" = "Linux" ] && [ "$(uname -m)" = "x86_64" ] || die "skrip ini hanya untuk Linux x86-64 (runner GitHub Actions)."

engine_tag
echo "Commit sumber: $COMMIT ($PROFILE), perubahan Amber: ${PATCH_SET:-tanpa}${PATCH_HASH:+ ($PATCH_HASH)}, NDK $NDK_VERSION, tag Release: $TAG"

if [ "$PUBLISH" = 1 ]; then
  command -v gh > /dev/null 2>&1 || die "--publish butuh perintah gh."
  [ -n "${GH_TOKEN:-${GITHUB_TOKEN:-}}" ] || die "--publish butuh GH_TOKEN."
  if gh release view "$TAG" > /dev/null 2>&1; then
    if [ "$FORCE" = 1 ]; then
      echo "Release $TAG sudah ada, akan diganti (--force)."
    else
      echo "Release $TAG sudah ada: tidak perlu membangun lagi (pakai force untuk membangun ulang)."
      {
        echo "### Mesin Rust: sudah ada"
        echo
        echo "Release \`$TAG\` sudah berisi mesin untuk commit \`${COMMIT:0:12}\` ($PROFILE${PATCH_SET:+, perubahan Amber: $PATCH_SET}). Tidak ada yang dibangun. Pilih *force* untuk membangun ulang."
      } | summary
      PHASE="selesai"
      exit 0
    fi
  fi
fi

# ---- 1. Sumber ----
phase 01-sumber "1/6 Ambil sumber (commit dipatok)"
if [ -n "$SRC_ARG" ]; then
  SRC="$(cd "$SRC_ARG" && pwd)"
else
  SRC="$WORK/src"
  rm -rf "$SRC"
  git init -q "$SRC"
  logged git -C "$SRC" fetch -q --depth 1 "$REPO" "$COMMIT"
  git -C "$SRC" checkout -q --detach FETCH_HEAD
fi
[ "$(git -C "$SRC" rev-parse HEAD)" = "$COMMIT" ] || die "HEAD sumber bukan commit yang dipatok ($COMMIT)."
if [ -f "$SRC/tools/android_build.py" ]; then
  LAYOUT=horizon
  NEED_FILES="tools/android_prepare.py tools/android_build.py research-lock.json rust-toolchain.toml LICENSE THIRD_PARTY_NOTICES.md"
elif [ -f "$SRC/packaging/android/build_apk.py" ]; then
  LAYOUT=starling
  NEED_FILES="Cargo.toml research-lock.json tools/ci/rust-version crates/sunrise-android/Cargo.toml crates/sunrise-theme/src/lib.rs packaging/android/build_apk.py packaging/android/native/java_launcher.c tools/build_android_exporters.py LICENSE LICENSING.md THIRD_PARTY_NOTICES.md"
else
  die "bentuk sumber tidak dikenal: tidak ada tools/android_build.py maupun packaging/android/build_apk.py. Patokan perlu ditinjau."
fi
for f in $NEED_FILES; do
  [ -f "$SRC/$f" ] || die "sumber ($LAYOUT) tidak berisi $f: bentuk repo sumber berubah, patokan perlu ditinjau."
done
echo "Bentuk sumber: $LAYOUT"

# Perubahan kecil milik AmberLauncher (third_party/horizon-patches/<patch_set>/*.diff), diterapkan berurutan nama.
# Salinan --src yang sudah pernah diberi patch dikenali dan dilewati. Tidak ada commit baru dibuat.
if [ -n "$PATCH_SET" ]; then
  PATCH_DIR="$ROOT/third_party/horizon-patches/$PATCH_SET"
  shopt -s nullglob
  PATCH_FILES=("$PATCH_DIR"/*.diff)
  shopt -u nullglob
  [ "${#PATCH_FILES[@]}" -gt 0 ] || die "patch_set=$PATCH_SET tidak punya berkas .diff di third_party/horizon-patches/$PATCH_SET/."
  for p in "${PATCH_FILES[@]}"; do
    if git -C "$SRC" apply --check "$p" > /dev/null 2>&1; then
      logged git -C "$SRC" apply "$p"
      echo "Perubahan Amber diterapkan: ${p##*/}"
    elif git -C "$SRC" apply --reverse --check "$p" > /dev/null 2>&1; then
      echo "Perubahan Amber sudah terpasang di sumber ini: ${p##*/}"
    else
      git -C "$SRC" apply --check "$p" 2>&1 | tee -a "$PHASE_LOG" || true
      die "${p##*/} tidak cocok dengan sumber pada commit yang dipatok. Buat ulang berkasnya dari sumber di commit itu."
    fi
  done
fi

# ---- 2. Alat ----
phase 02-alat "2/6 Siapkan alat (Python, JDK, NDK, Rust)"
python3 -c 'import sys; sys.exit(0 if sys.version_info >= (3, 11) else 1)' || die "butuh Python 3.11 atau lebih baru."

JDK="${HORIZON_ENGINE_JDK:-${JAVA_HOME:-}}"
[ -n "$JDK" ] && [ -x "$JDK/bin/javac" ] || die "JDK dengan javac tidak ditemukan (isi JAVA_HOME atau HORIZON_ENGINE_JDK ke JDK 25)."
JAVA_NEED="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["minecraft"]["java_major"])' "$SRC/research-lock.json")"
# Starling: launcher mengunduh berkas resmi Minecraft sendiri (StarlingFiles.kt) dengan patokan salinan di
# assets/starling-pins.json. Salinan itu harus sama dengan research-lock.json sumber yang dibangun; kalau beda
# (commit= di horizon-engine.properties dinaikkan tanpa memperbarui salinan), launcher akan menolak atau salah
# mengunduh, jadi build dihentikan di sini.
if [ "$ENGINE_NAME" = "starling" ]; then
  python3 - "$SRC/research-lock.json" "$ROOT/app/src/main/assets/starling-pins.json" <<'PY' || die "app/src/main/assets/starling-pins.json tidak sama dengan blok minecraft di research-lock.json sumber mesin. Salin ulang version, manifest_sha1, accepted_manifest_sha1, client_sha1, dan server_sha1 dari sumber."
import json, sys
lock = json.load(open(sys.argv[1]))["minecraft"]
pins = json.load(open(sys.argv[2]))
bad = [k for k in ("version", "manifest_sha1", "accepted_manifest_sha1", "client_sha1", "server_sha1")
       if lock.get(k) != pins.get(k)]
if bad:
    print("berbeda: " + ", ".join(bad), file=sys.stderr)
    sys.exit(1)
PY
  echo "Patokan berkas game: starling-pins.json cocok dengan research-lock.json"
fi
JAVA_HAVE="$("$JDK/bin/javac" -version 2>&1 | sed -n 's/^javac \([0-9]*\).*/\1/p' | head -n 1)"
[ -n "$JAVA_HAVE" ] && [ "$JAVA_HAVE" -ge "$JAVA_NEED" ] || die "butuh JDK $JAVA_NEED atau lebih baru untuk eksporter tabel data; yang ada: javac ${JAVA_HAVE:-?} di $JDK."
echo "JDK: javac $JAVA_HAVE ($JDK), dibutuhkan >= $JAVA_NEED"

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
NDK_HOME="$SDK_ROOT/ndk/$NDK_VERSION"
if [ ! -d "$NDK_HOME" ]; then
  echo "Memasang NDK $NDK_VERSION ..."
  # "yes" selalu berakhir dengan kode 141 (SIGPIPE) begitu sdkmanager selesai; hasil sebenarnya dicek di bawah.
  yes | "$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" "ndk;$NDK_VERSION" > /dev/null || true
fi
NDK_BIN="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
[ -x "$NDK_BIN/clang" ] || die "NDK $NDK_VERSION tidak ditemukan di $SDK_ROOT/ndk."
echo "NDK: $NDK_HOME"

# Alat build proyek sumber memilih NDK dan build-tools "terbaru" di folder SDK. Supaya yang dipakai pasti NDK yang
# dipatok (bukan NDK lain di runner), diberikan SDK mini berisi tepat satu NDK. Untuk kompilasi saja folder
# build-tools cukup ada dan tidak dipakai.
SDK_MINI="$WORK/sdk"
rm -rf "$SDK_MINI"
mkdir -p "$SDK_MINI/ndk" "$SDK_MINI/build-tools/35.0.0"
ln -s "$NDK_HOME" "$SDK_MINI/ndk/$NDK_VERSION"

if [ -f "$SRC/rust-toolchain.toml" ]; then
  RUST_CHANNEL="$(sed -n 's/^channel *= *"\([^"]*\)".*/\1/p' "$SRC/rust-toolchain.toml" | head -n 1)"
else
  # Starling mematok Rust di tools/ci/rust-version (dipakai CI-nya dan layanan mod-nya).
  RUST_CHANNEL="$(tr -d '[:space:]' < "$SRC/tools/ci/rust-version" 2> /dev/null || true)"
  RUST_CHANNEL="${RUST_CHANNEL:-stable}"
fi
[ -n "$RUST_CHANNEL" ] || die "rust-toolchain.toml sumber tidak menyebut channel."
command -v rustup > /dev/null 2>&1 || die "rustup tidak ditemukan."
# rust-src: build_apk.build_library membangun std bersama game (TLS_FLAGS) dan berhenti bila komponen ini tidak ada.
logged rustup toolchain install "$RUST_CHANNEL" --profile minimal --component rust-src --no-self-update
logged rustup target add --toolchain "$RUST_CHANNEL" aarch64-linux-android
export RUSTUP_TOOLCHAIN="$RUST_CHANNEL"
echo "Rust: $(rustc --version)"
if [ "$LAYOUT" = starling ]; then
  # Versi yang sama dengan CI proyek sumber (.github/workflows/android.yml).
  if ! cargo ndk --version > /dev/null 2>&1; then
    logged cargo install cargo-ndk --version 3.5.4 --locked
  fi
  echo "cargo-ndk: $(cargo ndk --version)"
fi

# ---- 2b. Mod native (hanya Starling) ----
# Bundel di native-mods/<id>/mixins/<id> disisipkan ke SALINAN sumber (yang sudah diberi perubahan Amber) oleh
# scripts/amber-mixins.py, lalu pustaka dikompilasi dari salinan itu. Alat sumber (horizon-mixins) tidak dipakai:
# repositorinya tidak bisa diunduh lagi.
TARGET_DIR="$WORK/target"
[ -z "${HORIZON_ENGINE_JOBS:-}" ] || export CARGO_BUILD_JOBS="$HORIZON_ENGINE_JOBS"
MIN_SDK=26
if [ "$LAYOUT" = starling ]; then
  MIN_SDK="$(sed -n 's/^MIN_SDK *= *\([0-9][0-9]*\).*/\1/p' "$SRC/packaging/android/build_apk.py" | head -n 1)"
  MIN_SDK="${MIN_SDK:-26}"
fi
LIB="$TARGET_DIR/aarch64-linux-android/$PROFILE/libsunrise_android.so"

# Kompilasi pustaka dari folder sumber $1 lewat build_apk.build_library milik sumber sendiri (halaman 16 KB, BuildId,
# TLS bawaan, std dibangun bersama game, CARGO_INCREMENTAL=0). Tanpa STARLING_ONLINE: build Starling yang main offline
# juga (akun offline dan Ely.by), sama seperti rilis Starling sendiri.
compile_starling() {
  (cd "$1" && logged timeout --kill-after=60 "${2:-7000}" env -u GH_TOKEN -u GITHUB_TOKEN -u STARLING_ONLINE \
    CARGO_TARGET_DIR="$TARGET_DIR" SUNRISE_TELEMETRY_URL=off \
    python3 - "$1/packaging/android" "$PROFILE" "$NDK_HOME" "$SDK_ROOT" <<'PY'
import pathlib
import sys
sys.path.insert(0, sys.argv[1])
import build_apk
build_apk.build_library(sys.argv[2], pathlib.Path(sys.argv[3]), pathlib.Path(sys.argv[4]))
PY
  )
}

# Menyusun mod native ke salinan sumber lalu mengompilasinya. Dipanggil di dalam `if`, jadi `set -e` tidak berlaku di
# sini: tiap langkah yang bisa gagal diakhiri `|| return 1`. Gagal = pemanggil membangun tanpa mod (tidak fatal).
native_mods_build() {
  local work mods id bundle
  [ -f "$SRC/packaging/android/native_mod_adapt.py" ] \
    || { echo "native_mods: packaging/android/native_mod_adapt.py tidak ada di sumber."; return 1; }
  work="$WORK/native-src"
  mods="$WORK/native-mods"
  rm -rf "$work" "$mods"
  mkdir -p "$work" "$mods"

  # Mod disisipkan ke salinan; sumber aslinya tetap bersih untuk cadangan tanpa mod.
  (cd "$SRC" && tar --exclude=./.git --exclude=./target -cf - .) | tar -xf - -C "$work" || return 1
  printf '%s\n' "$COMMIT" > "$work/.horizon-revision"

  # Bundel, tiap satu dipatok ke commit yang dibangun (commit Starling bukan commit Horizon).
  for id in $NATIVE_TRY; do
    bundle="$SRC/native-mods/$id/mixins/$id"
    case " $COMMUNITY_IDS " in *" $id "*) bundle="$WORK/community/$id" ;; esac
    [ -f "$bundle/horizon-mixin.toml" ] \
      || { echo "native_mods: '$id' tidak ada di sumber (native-mods/$id/mixins/$id/horizon-mixin.toml)."; return 1; }
    cp -r "$bundle" "$mods/$id" || return 1
    sed -i -E "s|^horizon_revision = \"[0-9a-f]*\"|horizon_revision = \"$COMMIT\"|" "$mods/$id/horizon-mixin.toml" || return 1
  done
  # Penyesuaian manifes milik sumber, lalu penyisipan. Galatnya masuk log supaya mod penyebabnya bisa dibuang.
  logged python3 "$SRC/packaging/android/native_mod_adapt.py" "$work" "$mods" || return 1
  logged python3 -I "$ROOT/scripts/amber-mixins.py" "$work" "$mods" || return 1
  local community=""
  for id in $NATIVE_TRY; do
    case " $COMMUNITY_IDS " in *" $id "*) community="$community $id" ;; esac
  done
  # shellcheck disable=SC2086
  [ -z "$community" ] || logged python3 -I "$ROOT/scripts/community-mods.py" register "$work" $community || return 1

  rm -f "$LIB"
  # Batas waktu: harus tersisa cukup untuk membangun mesin tanpa mod di dalam batas 120 menit job.
  COMPILE_LIMIT=$((4500 - (SECONDS - STARTED)))
  [ "$COMPILE_LIMIT" -gt 600 ] || { echo "native_mods: waktu tidak cukup untuk mencoba lagi."; return 1; }
  compile_starling "$work" "$COMPILE_LIMIT" || return 1
  [ -f "$LIB" ] || { echo "native_mods: kompilasi selesai tetapi pustaka tidak ada: $LIB"; return 1; }
  return 0
}

# Id yang diminta harus modul bawaan sumber (BUILTIN_NATIVE_MODS di build_apk.py, yang juga memeriksanya di tahap 3);
# diperiksa di sini supaya salah ketik gagal sekarang, bukan setelah kompilasi berjam-jam.
if [ "$LAYOUT" = starling ] && [ -n "$NATIVE_MODS" ]; then
  python3 - "$SRC/packaging/android/build_apk.py" > "$WORK/builtin-native-mods.txt" <<'PY' || die "BUILTIN_NATIVE_MODS tidak terbaca dari packaging/android/build_apk.py."
import ast, sys
tree = ast.parse(open(sys.argv[1], encoding="utf-8").read())
for node in tree.body:
    if isinstance(node, ast.Assign) and any(getattr(t, "id", "") == "BUILTIN_NATIVE_MODS" for t in node.targets):
        print(" ".join(ast.literal_eval(node.value)))
PY
  BUILTIN_IDS="$(cat "$WORK/builtin-native-mods.txt")"
  [ -n "$BUILTIN_IDS" ] || die "BUILTIN_NATIVE_MODS kosong atau tidak ditemukan di packaging/android/build_apk.py."
  for id in $NATIVE_MODS; do
    case " $BUILTIN_IDS " in
      *" $id "*) ;;
      *) die "native_mods: '$id' bukan modul bawaan sumber. Yang ada: $BUILTIN_IDS" ;;
    esac
  done
fi

# Id mod yang namanya disebut di baris galat log tahap ini mulai baris $1.
mod_suspects() {
  local id name errors
  errors="$(tail -n "+$1" "$PHASE_LOG" | sed -E 's/\x1b\[[0-9;]*[A-Za-z]//g' | { grep -E -A12 '^(error|Error)|E_[A-Z_]+' || true; })"
  [ -n "$errors" ] || return 0
  for id in $NATIVE_TRY; do
    if grep -qE -- "(mods/|mixins/|mod [\`'\"]?)$id([/\`'\":.,; ]|\$)|(^|[\`'\"[( ])$id(/[a-z0-9_-]+|[]\`'\"]|: )|amber_${id}_[A-Za-z0-9_]*::|amber-mod-${id}-" <<< "$errors"; then
      printf '%s ' "$id"
      continue
    fi
    for name in $(sed -n 's/^name = "\([A-Za-z0-9_]*\)"/\1/p' "$WORK/native-mods/$id/horizon-mixin.toml" 2> /dev/null); do
      if grep -qw -- "$name" <<< "$errors"; then
        printf '%s ' "$id"
        break
      fi
    done
  done
}

COMMUNITY_IDS=""
if [ "$LAYOUT" = starling ] && [ "${#COMMUNITY_FILES[@]}" -gt 0 ]; then
  rm -rf "$WORK/community"
  COMMUNITY_IDS="$(python3 -I "$ROOT/scripts/community-mods.py" unpack "$WORK/community" "${BUILTIN_IDS:-}" "${COMMUNITY_FILES[@]}" | tr '\n' ' ' | sed 's/ $//')"
  echo "Mod komunitas: ${COMMUNITY_IDS:-tidak ada yang bisa dipakai}"
fi

NATIVE_DROPPED=""
NATIVE_COMPILED=""
NATIVE_STATE="tidak diminta"
NATIVE_NOTE=""
LIB_BUILT=0
if [ "$LAYOUT" = starling ] && [ -n "$NATIVE_MODS$COMMUNITY_IDS" ]; then
  phase 02b-mod-native "2b/6 Kompilasi mesin dengan mod bawaan di dalamnya"
  NATIVE_WANTED="$(echo $NATIVE_MODS $COMMUNITY_IDS)"
  echo "Mod native diminta: $NATIVE_WANTED"
  NATIVE_TRY="$NATIVE_WANTED"
  for attempt in 1 2 3 4 5 6; do
    ATTEMPT_FROM=$(($(wc -l < "$PHASE_LOG") + 1))
    echo "Percobaan mod ke-$attempt: $NATIVE_TRY" | tee -a "$PHASE_LOG"
    if native_mods_build; then
      NATIVE_COMPILED="$NATIVE_TRY"
      NATIVE_STATE="dibuat"
      LIB_BUILT=1
      echo "Mod native masuk ke pustaka: $NATIVE_COMPILED" | tee -a "$PHASE_LOG"
      break
    fi
    rm -f "$LIB"
    BAD="$(mod_suspects "$ATTEMPT_FROM")"
    [ -n "$BAD" ] || break
    echo "Mod yang disebut di galat, dibuang: $BAD" | tee -a "$PHASE_LOG"
    # Layanan compile (HORIZON_ENGINE_REQUIRE_MODS): mod yang diminta pemain tidak boleh diam-diam hilang, dan membangun
    # ulang tanpa mod itu hanya membuang waktu. Berhenti di sini; gagalnya dilaporkan di blok pustaka-saja di bawah.
    for id in $BAD; do
      case " ${HORIZON_ENGINE_REQUIRE_MODS:-} " in
        *" $id "*) NATIVE_DROPPED="${NATIVE_DROPPED:-} $BAD"; break 2 ;;
      esac
    done
    NEXT=""
    for id in $NATIVE_TRY; do case " $BAD " in *" $id "*) ;; *) NEXT="$NEXT $id" ;; esac; done
    NATIVE_TRY="${NEXT# }"
    NATIVE_DROPPED="${NATIVE_DROPPED:-} $BAD"
    [ -n "$NATIVE_TRY" ] || break
  done
  if [ "$NATIVE_STATE" != dibuat ]; then
    NATIVE_STATE="gagal"
    echo "::warning title=Mod native gagal dikompilasi::Mesin dibangun TANPA mod native. Lognya ikut di Release (mod-log.txt)."
  elif [ -n "${NATIVE_DROPPED:-}" ]; then
    echo "::warning title=Sebagian mod native dibuang::Tidak ikut:$NATIVE_DROPPED. Lognya ikut di Release (mod-log.txt)."
  fi
  NATIVE_NOTE="$(sed -E 's/\x1b\[[0-9;]*[A-Za-z]//g' "$PHASE_LOG" 2> /dev/null | { grep -E '^(error|Error|ERROR)|native_mods:|panicked|E_[A-Z_]+' || true; } | head -n 15)"
  {
    echo "diminta: $NATIVE_WANTED"
    echo "masuk: ${NATIVE_COMPILED:-tidak ada}"
    echo "dibuang: ${NATIVE_DROPPED:- -}"
    echo
    sed -E 's/\x1b\[[0-9;]*[A-Za-z]//g' "$PHASE_LOG" | tail -n 3000
  } > "$OUT/mod-log.txt"
fi

# ---- 2c. Layanan compile (compile-service/README.md): hanya pustaka ----
# HORIZON_ENGINE_LIB_ONLY=1: berhenti setelah pustaka dengan mod terkompilasi jadi (tanpa data, Java, paket, 32-bit, Release).
# Hasil: $OUT/libhorizon_android.so (di-strip) dan $OUT/compiled.txt. HORIZON_ENGINE_REQUIRE_MODS = id yang HARUS ikut:
# bila ada yang gagal, build gagal (bukan menerbitkan mesin tanpa mod itu).
if [ -n "${HORIZON_ENGINE_LIB_ONLY:-}" ]; then
  [ "$LIB_BUILT" = 1 ] || die "pustaka dengan mod tidak jadi dikompilasi (lihat mod-log.txt)."
  for id in ${HORIZON_ENGINE_REQUIRE_MODS:-}; do
    case " $NATIVE_COMPILED " in
      *" $id "*) ;;
      *) die "mod '$id' gagal dikompilasi (lihat mod-log.txt)." ;;
    esac
  done
  phase 05-kemas "Strip pustaka (hanya pustaka)"
  [ -f "$LIB" ] || die "pustaka tidak ada: $LIB"
  cp "$LIB" "$OUT/libhorizon_android.so"
  logged "$NDK_BIN/llvm-strip" --strip-unneeded "$OUT/libhorizon_android.so"
  printf '%s\n' "$NATIVE_COMPILED" > "$OUT/compiled.txt"
  echo "Pustaka: $(wc -c < "$OUT/libhorizon_android.so" | tr -d ' ') byte, mod di dalamnya: $NATIVE_COMPILED"
  end_phase
  PHASE="selesai"
  exit 0
fi

# ---- 3. Data ----
phase 03-data "3/6 Siapkan tabel data (unduh berkas Mojang sementara, jalankan eksporter)"
if [ "$LAYOUT" = starling ]; then
  echo "Mesin menyiapkan data game di HP: tidak ada tabel data dan tidak ada berkas Mojang yang diunduh."
  # Aset APK Starling lewat fungsi sumber sendiri (build_apk.assets): prepare-kit.zip (eksporter dikompilasi dengan JDK),
  # lowbudget.zip, StarlingVisuals.zip (shader bawaan), font, dan mod native bawaan.
  STARLING_OUT="$WORK/starling-out"
  rm -rf "$STARLING_OUT"
  mkdir -p "$STARLING_OUT"
  BUNDLED_COMPILED=""
  COMMUNITY_COMPILED=""
  for id in $NATIVE_COMPILED; do
    case " $COMMUNITY_IDS " in
      *" $id "*) COMMUNITY_COMPILED="$COMMUNITY_COMPILED $id" ;;
      *) BUNDLED_COMPILED="$BUNDLED_COMPILED $id" ;;
    esac
  done
  (cd "$SRC" && logged env SUNRISE_TELEMETRY_URL=off JAVA_HOME="$JDK" PATH="$JDK/bin:$PATH" \
    STARLING_APK_NATIVE_MODS="$BUNDLED_COMPILED" python3 - "$SRC" "$STARLING_OUT" <<'PY'
import pathlib
import sys
sys.path.insert(0, sys.argv[1] + "/packaging/android")
import build_apk
build_apk.assets(pathlib.Path(sys.argv[2]))
PY
  )
  [ -f "$STARLING_OUT/assets/prepare-kit.zip" ] || die "aset mesin tidak terbentuk: prepare-kit.zip tidak ada."
  if [ -n "$COMMUNITY_COMPILED" ]; then
    mkdir -p "$STARLING_OUT/assets/native-mods"
    echo $NATIVE_COMPILED > "$STARLING_OUT/assets/native-mods/compiled.txt"
    # Lisensi mod komunitas ikut di APK.
    for id in $COMMUNITY_COMPILED; do
      for f in "$WORK/community/$id/LICENSE" "$WORK/community/$id/NOTICE"; do
        if [ -f "$f" ]; then
          mkdir -p "$STARLING_OUT/assets/licenses/community-$id"
          cp "$f" "$STARLING_OUT/assets/licenses/community-$id/"
        fi
      done
    done
  fi
  # Kelas Java dan resource yang HARUS cocok dengan pustaka native (fungsi JNI terikat pada nama kelasnya). Diambil dari
  # sumber SETELAH perubahan Amber diterapkan, dan dikemas bersama pustakanya supaya selalu satu commit. Hanya paket
  # io/github/juanluci/starling dan resource values (tema dan ikon milik Amber tidak ikut).
  FILES_STAGE="$WORK/starling-files"
  rm -rf "$FILES_STAGE" "$WORK/starling-files.zip"
  mkdir -p "$FILES_STAGE/java/io/github/juanluci" "$FILES_STAGE/res/values"
  cp -r "$SRC/packaging/android/java/io/github/juanluci/starling" "$FILES_STAGE/java/io/github/juanluci/starling"
  cp "$SRC"/packaging/android/res/values/*.xml "$FILES_STAGE/res/values/"
  # Tema dan warna latar ikon sudah dimiliki Amber (nama sumber daya yang sama bentrok).
  rm -f "$FILES_STAGE/res/values/themes.xml" "$FILES_STAGE/res/values/ic_launcher_background.xml"
  # Warna layar diagnostik dibuat saat build oleh build_apk.link_resources() dari palet gelap crates/sunrise-theme: sama di sini.
  python3 - "$SRC" "$FILES_STAGE/res/values/starling-colors.xml" <<'PY'
import pathlib
import re
import sys
theme = pathlib.Path(sys.argv[1], "crates/sunrise-theme/src/lib.rs").read_text(encoding="utf-8")
dark = theme.split("pub const DARK: Palette = Palette {", 1)[1].split("};", 1)[0]
colors = dict(re.findall(r"(\w+): 0x([0-9a-fA-F]{6})", dark))
names = ("page", "rule", "ink", "ink_soft", "accent", "on_accent")
entries = "\n".join(f'<color name="starling_{n}">#{colors[n]}</color>' for n in names)
pathlib.Path(sys.argv[2]).write_text(f"<resources>\n{entries}\n</resources>\n", encoding="utf-8")
PY
  cp -r "$STARLING_OUT/assets" "$FILES_STAGE/assets"
  (cd "$FILES_STAGE" && zip -q -X -r "$WORK/starling-files.zip" java res assets)
  echo "Berkas mesin untuk APK: $(wc -c < "$WORK/starling-files.zip" | tr -d ' ') byte ($(find "$FILES_STAGE" -type f | wc -l | tr -d ' ') berkas)"
else
MC_VERSION="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["minecraft"]["version"])' "$SRC/research-lock.json")"
RESOURCES="$SRC/.local/horizon-client/$MC_VERSION"
if [ -f "$RESOURCES/horizon-resources.json" ] && [ -f "$RESOURCES/worldgen/blocks/structure-blocks.json" ]; then
  echo "Tabel data untuk Minecraft $MC_VERSION sudah ada, dipakai ulang."
else
  # Lewat scripts/prepare-horizon-data.py: memakai berkas versi Mojang yang dipatok proyek sumber, bukan yang
  # kebetulan terbit ulang hari ini (horizon-prepare menolak yang tidak dikenalnya).
  (cd "$SRC" && logged env HORIZON_TELEMETRY_URL=off python3 "$ROOT/scripts/prepare-horizon-data.py" "$SRC" --java-home "$JDK")
fi
fi

# ---- 4. Kompilasi ----
phase 04-kompilasi "4/6 Kompilasi mesin Rust (arm64, profil $PROFILE)"
if [ "$LAYOUT" = starling ]; then
  # Sudah dikompilasi di tahap 2b bila mod native berhasil disusun; selain itu (tanpa mod, atau gagal) tanpa mod.
  if [ "$LIB_BUILT" = 1 ]; then
    echo "Pustaka sudah dikompilasi di tahap 2b (dengan mod native): $NATIVE_COMPILED"
  else
    compile_starling "$SRC"
  fi
else
  (cd "$SRC" && logged env CARGO_TARGET_DIR="$TARGET_DIR" HORIZON_TELEMETRY_URL=off python3 tools/android_build.py \
    --abi arm64-v8a --public --rust-only --profile "$PROFILE" --sdk "$SDK_MINI" --java-home "$JDK")
fi
LIB="$TARGET_DIR/aarch64-linux-android/$PROFILE/libsunrise_android.so"
[ -f "$LIB" ] || die "kompilasi selesai tetapi pustaka tidak ada: $LIB"
echo "Pustaka mentah: $(wc -c < "$LIB" | tr -d ' ') byte"

# ---- 5. Kemas ----
phase 05-kemas "5/6 Strip pustaka, susun tabel data, kemas"
STAGE="$WORK/stage"
rm -rf "$STAGE"
mkdir -p "$STAGE"
cp "$LIB" "$STAGE/libhorizon_android.so"
# Sama seperti jalur APK proyek sumber: llvm-strip --strip-unneeded.
logged "$NDK_BIN/llvm-strip" --strip-unneeded "$STAGE/libhorizon_android.so"
if [ "$LAYOUT" = starling ]; then
  # Peluncur `java` dan `javac` untuk menyiapkan game di HP, pustaka GPU driver (libadrenotools), dan runtime C++:
  # dibuat oleh fungsi build_apk milik sumber (sebuah aplikasi hanya boleh menjalankan program dari folder pustakanya).
  EXTRA_LIBS="$(cd "$SRC" && logged python3 - "$SRC/packaging/android" "$STAGE" "$NDK_HOME" <<'PY' | tail -n 1
import pathlib
import shutil
import sys
sys.path.insert(0, sys.argv[1])
import build_apk
out = pathlib.Path(sys.argv[2])
ndk = pathlib.Path(sys.argv[3])
libraries = build_apk.build_launchers(ndk, out)
libraries.update(build_apk.build_adrenotools(ndk, out))
for name, path in libraries.items():
    if pathlib.Path(path).parent != out:
        shutil.copyfile(path, out / name)
print(" ".join(sorted(libraries)))
PY
)"
  [ -n "$EXTRA_LIBS" ] || die "pustaka pendamping (peluncur java dan adrenotools) tidak terbentuk."
  EXTRA_ARGS=()
  for n in $EXTRA_LIBS; do
    [ -f "$STAGE/$n" ] || die "pustaka pendamping tidak ada: $STAGE/$n"
    EXTRA_ARGS+=(--extra "$STAGE/$n")
  done
  echo "Pustaka pendamping: $EXTRA_LIBS"
  logged bash "$ROOT/scripts/package-horizon-engine.sh" \
    --so "$STAGE/libhorizon_android.so" --license-dir "$SRC" --out "$OUT" \
    "${EXTRA_ARGS[@]}" \
    --files-zip "$WORK/starling-files.zip" \
    --repo "$REPO" --commit "$COMMIT" --profile "$PROFILE" --patch-set "$PATCH_SET" --patch-hash "$PATCH_HASH" --rust "$(rustc --version)" --ndk "$NDK_VERSION" \
    --readelf "$NDK_BIN/llvm-readelf"
else
# Tabel data dibuat oleh fungsi proyek sumber sendiri; hanya berkas hasil generate yang diizinkan untuk build
# publik (daftar putih generated_engine_file di tools/android_build.py).
if ! DATA_ZIP="$(cd "$SRC" && python3 - "$SRC" 2> "$STAGE/python.err" <<'PY'
import sys
sys.path.insert(0, sys.argv[1] + '/tools')
import android_build
print(android_build.engine_data(True))
PY
)"; then
  tee -a "$PHASE_LOG" < "$STAGE/python.err" >&2
  die "gagal menyusun tabel data."
fi
DATA_ZIP="$(printf '%s\n' "$DATA_ZIP" | tail -n 1)"
[ -f "$DATA_ZIP" ] || die "tabel data tidak terbentuk: $DATA_ZIP"
logged bash "$ROOT/scripts/package-horizon-engine.sh" \
  --so "$STAGE/libhorizon_android.so" --data "$DATA_ZIP" --license-dir "$SRC" --out "$OUT" \
  --repo "$REPO" --commit "$COMMIT" --profile "$PROFILE" --patch-set "$PATCH_SET" --patch-hash "$PATCH_HASH" --rust "$(rustc --version)" --ndk "$NDK_VERSION" \
  --readelf "$NDK_BIN/llvm-readelf"
fi

# ---- 5b. Mesin 32-bit (armeabi-v7a), eksperimental ----
# Tidak pernah menggagalkan run: bila apa pun di sini gagal, paket 32-bit tidak dibuat dan Release terbit dengan paket
# arm64 saja. Build 32-bit proyek sumber: tanpa fitur bawaan kecuali audio (tanpa runtime mod .hmod), API 27.
ARM32_STATE="dilewati"
ARM32_NOTE=""
build_arm32() {
  local lib32 stage32
  logged rustup target add --toolchain "$RUST_CHANNEL" armv7-linux-androideabi || return 1
  (cd "$SRC" && logged env CARGO_TARGET_DIR="$TARGET_DIR" HORIZON_TELEMETRY_URL=off python3 tools/android_build.py \
    --abi armeabi-v7a --public --rust-only --profile "$PROFILE" --sdk "$SDK_MINI" --java-home "$JDK") || return 1
  lib32="$TARGET_DIR/armv7-linux-androideabi/$PROFILE/libhorizon_android.so"
  if [ ! -f "$lib32" ]; then
    echo "kompilasi selesai tetapi pustaka 32-bit tidak ada: $lib32"
    return 1
  fi
  echo "Pustaka mentah 32-bit: $(wc -c < "$lib32" | tr -d ' ') byte"
  stage32="$WORK/stage32"
  rm -rf "$stage32"
  mkdir -p "$stage32"
  cp "$lib32" "$stage32/libhorizon_android.so" || return 1
  logged "$NDK_BIN/llvm-strip" --strip-unneeded "$stage32/libhorizon_android.so" || return 1
  logged bash "$ROOT/scripts/package-horizon-engine.sh" --abi armeabi-v7a \
    --so "$stage32/libhorizon_android.so" --data "$DATA_ZIP" --license-dir "$SRC" --out "$OUT" \
    --repo "$REPO" --commit "$COMMIT" --profile "$PROFILE" --patch-set "$PATCH_SET" --patch-hash "$PATCH_HASH" --rust "$(rustc --version)" --ndk "$NDK_VERSION" \
    --readelf "$NDK_BIN/llvm-readelf" || return 1
}
if [ "$LAYOUT" = starling ]; then
  ARM32_NOTE="mesin Rust belum dibangun untuk 32-bit"
  echo "Mesin 32-bit: $ARM32_NOTE"
elif [ "${HORIZON_ENGINE_ARM32:-on}" = "off" ]; then
  ARM32_NOTE="dimatikan (HORIZON_ENGINE_ARM32=off)"
  echo "Mesin 32-bit: $ARM32_NOTE"
else
  phase 05b-arm32 "5b/6 Kompilasi mesin 32-bit (armeabi-v7a, eksperimental, profil $PROFILE)"
  if build_arm32; then
    ARM32_STATE="dibuat"
  else
    ARM32_STATE="gagal"
    rm -f "$OUT/$BUNDLE_NAME32" "$OUT/$BUNDLE_NAME32.sha256"
    ARM32_NOTE="$(sed -E 's/\x1b\[[0-9;]*[A-Za-z]//g' "$PHASE_LOG" 2> /dev/null | grep -E '^(error|Error|ERROR)|panicked|No such file|not found' | head -n 10 || true)"
    echo "::warning title=Mesin 32-bit gagal dibangun::Paket arm64 tetap terbit tanpa paket 32-bit. Baris galatnya ada di ringkasan run."
  fi
fi

# ---- 6. Terbitkan ----
if [ "$PUBLISH" = 1 ]; then
  phase 06-terbit "6/6 Terbitkan Release $TAG"
  if gh release view "$TAG" > /dev/null 2>&1; then
    logged gh release delete "$TAG" --cleanup-tag --yes
  fi
  NOTES="$WORK/release-notes.md"
  {
    echo "Mesin Rust Amber untuk Android arm64, dikompilasi dari sumber oleh workflow di repo ini."
    echo
    [ -z "$NATIVE_COMPILED" ] || echo "- Mod bawaan di dalam pustaka: $NATIVE_COMPILED"
    [ -z "${NATIVE_DROPPED:-}" ] || echo "- Mod yang gagal dan tidak ikut:$NATIVE_DROPPED"
    [ "$NATIVE_STATE" != gagal ] || echo "- **Mod gagal dikompilasi**: mesin ini tanpa mod (lihat mod-log.txt)."
    echo "- Profil: $PROFILE, NDK $NDK_VERSION, $(rustc --version)"
    echo "- Lisensi (PolyForm Shield 1.0.0 dan Sunrise Additional Terms, LICENSING.md) ada di dalam paket dan ikut di APK."
    echo
    echo "**Ini bukan rilis aplikasi.** Berkas di sini dipasang otomatis ke APK oleh build GitHub Actions."
  } > "$NOTES"
  TARGET_SHA="${GITHUB_SHA:-$(git -C "$ROOT" rev-parse HEAD)}"
  # Pra-rilis dengan tag bukan nomor versi: tidak dianggap pembaruan aplikasi dan tidak mengubah penomoran versi.
  ASSETS=("$OUT/$BUNDLE_NAME" "$OUT/$BUNDLE_NAME.sha256")
  [ ! -f "$OUT/mod-log.txt" ] || ASSETS+=("$OUT/mod-log.txt")
  logged gh release create "$TAG" "${ASSETS[@]}" \
    --prerelease --target "$TARGET_SHA" --title "Mesin Rust ${COMMIT:0:12}${PATCH_SET:+ + $PATCH_SET}" --notes-file "$NOTES"
else
  echo "Tanpa --publish: paket ada di $OUT"
fi
end_phase
PHASE="selesai"

# ---- Ringkasan ----
M="$(mktemp)"
unzip -p "$OUT/$BUNDLE_NAME" engine.properties > "$M"
val() { { grep -E "^$1=" "$M" || true; } | tail -n 1 | sed -E 's/^[^=]*=//'; }
{
  echo "### Mesin Rust berhasil dibangun"
  echo
  echo "- Commit sumber: \`${COMMIT:0:12}\` ($PROFILE)${PATCH_SET:+, perubahan Amber: $PATCH_SET}"
  echo "- Alat: $(val rust), NDK $NDK_VERSION${JAVA_HAVE:+, javac $JAVA_HAVE}"
  echo "- \`libhorizon_android.so\` (di-strip): $(val so_bytes) byte, sha256 \`$(val so_sha256)\`"
  if [ "$LAYOUT" = starling ]; then
    echo "- Pustaka pendamping: $(val extras)"
    case "$NATIVE_STATE" in
      dibuat) echo "- Mod native di dalam pustaka: $NATIVE_COMPILED" ;;
      gagal)
        echo "- Lihat mod-log.txt di Release."
        echo "- Mod native: **GAGAL dikompilasi**; mesin dibangun TANPA mod (diminta: $NATIVE_MODS). Layar Mod Amber tidak menampilkan modul bawaan."
        if [ -n "$NATIVE_NOTE" ]; then
          echo
          echo "Baris galat tahap 2b:"
          echo
          echo '```'
          printf '%s\n' "$NATIVE_NOTE"
          echo '```'
        fi
        ;;
      *) echo "- Mod native: tidak diminta (native_mods kosong), pustaka tanpa mod." ;;
    esac
  else
    echo "- \`engine-data.zip\`: $(val data_bytes) byte"
  fi
  echo "- Paket arm64: $(wc -c < "$OUT/$BUNDLE_NAME" | tr -d ' ') byte, sha256 \`$(cut -d' ' -f1 "$OUT/$BUNDLE_NAME.sha256")\`"
  case "$ARM32_STATE" in
    dibuat) echo "- Paket 32-bit (armeabi-v7a, eksperimental): $(wc -c < "$OUT/$BUNDLE_NAME32" | tr -d ' ') byte, sha256 \`$(cut -d' ' -f1 "$OUT/$BUNDLE_NAME32.sha256")\`" ;;
    gagal)
      echo "- Paket 32-bit: **GAGAL dibangun** (paket arm64 tidak terpengaruh; APK 32-bit dibangun tanpa mesin Rust)."
      if [ -n "$ARM32_NOTE" ]; then
        echo
        echo "Baris galat mesin 32-bit:"
        echo
        echo '```'
        printf '%s\n' "$ARM32_NOTE"
        echo '```'
      fi
      ;;
    *) echo "- Paket 32-bit: dilewati, $ARM32_NOTE." ;;
  esac
  [ "$PUBLISH" = 1 ] && echo "- Release: \`$TAG\` (pra-rilis). Build APK berikutnya memasangnya otomatis." || true
  echo
  echo "| Tahap | Waktu |"
  echo "|---|---|"
  for t in "${TIMES[@]}"; do
    echo "| ${t%%|*} | $(fmt_time "${t##*|}") |"
  done
  echo
  echo "Total: $(fmt_time $((SECONDS - STARTED)))"
} | tee /dev/stderr | summary
rm -f "$M"
