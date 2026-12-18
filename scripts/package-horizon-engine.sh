#!/usr/bin/env bash
# Mengemas mesin Rust (Horizon) yang sudah dikompilasi menjadi satu paket zip untuk Release repo ini.
# Dipanggil oleh scripts/build-horizon-engine.sh; dipisah supaya bisa diuji tanpa mengompilasi apa pun.
#
# Isi paket (nama berkas tetap, dibaca scripts/fetch-horizon-engine.sh):
#   libhorizon_android.so        mesinnya (arm64 atau armeabi-v7a sesuai --abi, sudah di-strip)
#   engine-data.zip              tabel data mesin hasil generate (hanya schema 1: Horizon Android 0.7.x)
#   starling-files.zip           (schema 2, --files-zip) java/, res/values/, assets/ untuk APK, satu commit dengan pustaka
#   <pustaka pendamping>         berkas --extra (schema 2: Starling, mis. libstarling_java.so), semuanya ELF sesuai --abi
#   LICENSE, LICENSING.md, THIRD_PARTY_NOTICES.md   pemberitahuan lisensi dari sumber yang dikompilasi
#   engine.properties            keterangan: sumber, commit, perubahan Amber (patch_set dan hash isinya), versi alat, ukuran dan SHA-256 tiap berkas
#
# Pemakaian:
#   package-horizon-engine.sh --so BERKAS [--data BERKAS | --extra BERKAS ...] --license-dir FOLDER --out FOLDER \
#       --repo URL --commit SHA40 --profile release|fast [--abi arm64-v8a|armeabi-v7a] [--patch-set NAMA --patch-hash HEX8] \
#       [--rust VERSI] [--ndk VERSI] [--readelf ALAT]
#
# Hasil: FOLDER/rust-engine-<abi>.zip dan FOLDER/rust-engine-<abi>.zip.sha256 (abi bawaan arm64-v8a)

set -euo pipefail

die() { echo "package-horizon-engine: $*" >&2; exit 1; }

EXTRAS=()
FILES_ZIP=""
SO="" DATA="" LICENSE_DIR="" OUT="" REPO="" COMMIT="" PROFILE="" PATCH_SET="" PATCH_HASH="" RUST="" NDK="" READELF="" ABI="arm64-v8a"
while [ $# -gt 0 ]; do
  case "$1" in
    --so | --data | --license-dir | --out | --repo | --commit | --profile | --patch-set | --patch-hash | --rust | --ndk | --readelf | --abi | --extra | --files-zip)
      [ $# -ge 2 ] || die "$1 butuh nilai."
      case "$1" in
        --extra) EXTRAS+=("$2") ;;
        --files-zip) FILES_ZIP="$2" ;;
        --so) SO="$2" ;;
        --data) DATA="$2" ;;
        --license-dir) LICENSE_DIR="$2" ;;
        --out) OUT="$2" ;;
        --repo) REPO="$2" ;;
        --commit) COMMIT="$2" ;;
        --profile) PROFILE="$2" ;;
        --patch-set) PATCH_SET="$2" ;;
        --patch-hash) PATCH_HASH="$2" ;;
        --rust) RUST="$2" ;;
        --ndk) NDK="$2" ;;
        --readelf) READELF="$2" ;;
        --abi) ABI="$2" ;;
      esac
      shift 2
      ;;
    -h | --help)
      awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "$0"
      exit 0
      ;;
    *) die "argumen tidak dikenal: $1" ;;
  esac
done

for v in SO LICENSE_DIR OUT REPO COMMIT PROFILE; do
  [ -n "${!v}" ] || die "argumen wajib kurang: $v"
done
[[ $COMMIT =~ ^[0-9a-f]{40}$ ]] || die "commit harus 40 digit heksadesimal."
case "$PROFILE" in release | fast) ;; *) die "profile harus release atau fast." ;; esac
[[ -z $PATCH_SET || $PATCH_SET =~ ^[a-z0-9]{1,20}$ ]] || die "patch-set hanya boleh huruf kecil dan angka (paling banyak 20 karakter)."
if [ -n "$PATCH_SET" ]; then
  [[ $PATCH_HASH =~ ^[0-9a-f]{8}$ ]] || die "patch-hash harus 8 digit heksadesimal bila patch-set diisi."
else
  [ -z "$PATCH_HASH" ] || die "patch-hash tanpa patch-set."
fi
case "$ABI" in
  arm64-v8a | armeabi-v7a) ;;
  *) die "abi harus arm64-v8a atau armeabi-v7a." ;;
esac
BUNDLE_NAME="rust-engine-$ABI.zip"
[ -f "$SO" ] || die "pustaka tidak ada: $SO"
# schema 1 = dengan tabel data (--data); schema 2 = tanpa data, dengan pustaka pendamping (--extra).
if [ -n "$DATA" ]; then
  SCHEMA=1
  [ ${#EXTRAS[@]} -eq 0 ] || die "--data dan --extra tidak boleh bersama."
  [ -f "$DATA" ] || die "data mesin tidak ada: $DATA"
else
  SCHEMA=2
  [ ${#EXTRAS[@]} -gt 0 ] || die "isi --data (schema 1) atau --extra (schema 2)."
fi
if [ -n "$FILES_ZIP" ]; then
  [ "$SCHEMA" = 2 ] || die "--files-zip hanya untuk schema 2."
  [ -f "$FILES_ZIP" ] || die "berkas zip Starling tidak ada: $FILES_ZIP"
  unzip -tq "$FILES_ZIP" > /dev/null 2>&1 || die "zip Starling bukan zip yang utuh: $FILES_ZIP"
fi
for x in ${EXTRAS[@]+"${EXTRAS[@]}"}; do
  [ -f "$x" ] || die "pustaka pendamping tidak ada: $x"
  [[ $(basename "$x") =~ ^[A-Za-z0-9_+.-]+\.so$ ]] || die "nama pustaka pendamping tidak sah: $(basename "$x")"
done
for f in LICENSE LICENSING.md THIRD_PARTY_NOTICES.md; do
  [ -f "$LICENSE_DIR/$f" ] || die "berkas lisensi tidak ada: $LICENSE_DIR/$f"
done
command -v zip > /dev/null 2>&1 || die "perintah zip tidak ditemukan."
command -v unzip > /dev/null 2>&1 || die "perintah unzip tidak ditemukan."

sha256_of() {
  if command -v sha256sum > /dev/null 2>&1; then sha256sum "$1" | cut -d' ' -f1; else shasum -a 256 "$1" | cut -d' ' -f1; fi
}
size_of() { wc -c < "$1" | tr -d '[:space:]'; }

# Kepala ELF little-endian: 7f 45 4c 46, kelas (01 = 32-bit, 02 = 64-bit), data 01, dan e_machine (byte 18-19):
# b7 00 = AArch64 (arm64), 28 00 = ARM (armeabi-v7a).
HEADER="$(od -An -v -tx1 -N20 "$SO" | tr -d ' \n')"
if [ "$ABI" = "arm64-v8a" ]; then
  WANT_ELF="7f454c4602" WANT_MACHINE="b700" WANT_DESC="ELF 64-bit arm64 (AArch64)"
else
  WANT_ELF="7f454c4601" WANT_MACHINE="2800" WANT_DESC="ELF 32-bit ARM (armeabi-v7a)"
fi
if [ "${HEADER:0:10}" != "$WANT_ELF" ] || [ "${HEADER:10:2}" != "01" ] || [ "${HEADER:36:4}" != "$WANT_MACHINE" ]; then
  die "$SO bukan pustaka $WANT_DESC."
fi
if [ -n "$DATA" ]; then
  unzip -tq "$DATA" > /dev/null 2>&1 || die "data mesin bukan zip yang utuh: $DATA"
fi
# Pustaka pendamping harus ELF sesuai ABI, sama ketatnya dengan pustaka utama.
for x in ${EXTRAS[@]+"${EXTRAS[@]}"}; do
  XH="$(od -An -v -tx1 -N20 "$x" | tr -d ' \n')"
  if [ "${XH:0:10}" != "$WANT_ELF" ] || [ "${XH:36:4}" != "$WANT_MACHINE" ]; then
    die "$(basename "$x") bukan pustaka $WANT_DESC."
  fi
done

# Build ID membantu mencocokkan laporan crash dengan simbol; bila alatnya tidak ada, dikosongkan.
BUILD_ID=""
if [ -n "$READELF" ] && [ -x "$(command -v "$READELF" 2> /dev/null || true)" ]; then
  BUILD_ID="$("$READELF" --notes "$SO" 2> /dev/null | sed -n 's/.*Build ID: *\([0-9a-f]*\).*/\1/p' | head -n 1 || true)"
fi

mkdir -p "$OUT"
OUT="$(cd "$OUT" && pwd)"
STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT

cp "$SO" "$STAGE/libhorizon_android.so"
if [ -n "$DATA" ]; then cp "$DATA" "$STAGE/engine-data.zip"; fi
if [ -n "$FILES_ZIP" ]; then cp "$FILES_ZIP" "$STAGE/starling-files.zip"; fi
EXTRA_NAMES=()
for x in ${EXTRAS[@]+"${EXTRAS[@]}"}; do
  cp "$x" "$STAGE/$(basename "$x")"
  EXTRA_NAMES+=("$(basename "$x")")
done
cp "$LICENSE_DIR/LICENSE" "$LICENSE_DIR/LICENSING.md" "$LICENSE_DIR/THIRD_PARTY_NOTICES.md" "$STAGE/"

{
  echo "schema=$SCHEMA"
  echo "abi=$ABI"
  echo "source_repo=$REPO"
  echo "source_commit=$COMMIT"
  echo "profile=$PROFILE"
  echo "patch_set=$PATCH_SET"
  echo "patch_hash=$PATCH_HASH"
  echo "rust=$RUST"
  echo "ndk=$NDK"
  echo "build_id=$BUILD_ID"
  echo "built_at=$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "so_bytes=$(size_of "$STAGE/libhorizon_android.so")"
  echo "so_sha256=$(sha256_of "$STAGE/libhorizon_android.so")"
  if [ -n "$DATA" ]; then
    echo "data_bytes=$(size_of "$STAGE/engine-data.zip")"
    echo "data_sha256=$(sha256_of "$STAGE/engine-data.zip")"
  fi
  if [ -n "$FILES_ZIP" ]; then
    echo "files_bytes=$(size_of "$STAGE/starling-files.zip")"
    echo "files_sha256=$(sha256_of "$STAGE/starling-files.zip")"
  fi
  if [ ${#EXTRA_NAMES[@]} -gt 0 ]; then
    echo "extras=${EXTRA_NAMES[*]}"
    for n in "${EXTRA_NAMES[@]}"; do
      echo "extra_sha256.$n=$(sha256_of "$STAGE/$n")"
    done
  fi
} > "$STAGE/engine.properties"

rm -f "$OUT/$BUNDLE_NAME" "$OUT/$BUNDLE_NAME.sha256"
# -X: tanpa atribut tambahan; urutan tetap supaya hasilnya mudah dibandingkan.
ZIP_FILES=(engine.properties libhorizon_android.so)
[ -z "$DATA" ] || ZIP_FILES+=(engine-data.zip)
[ -z "$FILES_ZIP" ] || ZIP_FILES+=(starling-files.zip)
ZIP_FILES+=(${EXTRA_NAMES[@]+"${EXTRA_NAMES[@]}"} LICENSE LICENSING.md THIRD_PARTY_NOTICES.md)
(cd "$STAGE" && zip -q -X "$OUT/$BUNDLE_NAME" "${ZIP_FILES[@]}")
unzip -tq "$OUT/$BUNDLE_NAME" > /dev/null 2>&1 || die "paket yang baru dibuat tidak lolos pemeriksaan zip."
echo "$(sha256_of "$OUT/$BUNDLE_NAME")  $BUNDLE_NAME" > "$OUT/$BUNDLE_NAME.sha256"

echo "Paket: $OUT/$BUNDLE_NAME ($(size_of "$OUT/$BUNDLE_NAME") byte)"
echo "SHA-256 paket: $(cut -d' ' -f1 "$OUT/$BUNDLE_NAME.sha256")"
