#!/usr/bin/env python3
"""Langkah-langkah job layanan "Compile mod Rust" (compile-service/README.md). Hanya pustaka standar Python.

  amber-compile-job.py split BUNDEL.bin FOLDER
      memecah badan permintaan aplikasi ([u32 besar][byte]...) menjadi FOLDER/01.hnmod, 02.hnmod, ...
  amber-compile-job.py check FOLDER ROOT CARGO.lock
      memeriksa tiap .hnmod: aturan community-mods.py (tanpa build.rs, proc-macro, include!, ...), id tidak bentrok dengan
      mod komunitas yang sudah ada di ROOT/community-mods, dan SEMUA dependensi crates.io harus sudah ada di Cargo.lock
      mesin (supaya kode pihak ketiga yang belum pernah ditinjau tidak ikut dikompilasi di runner). Mencetak id, satu per
      baris, dan menulisnya ke FOLDER/ids.txt. Gagal: kode 2, alasannya satu baris di stderr.
  amber-compile-job.py engine-id ROOT
      id mesin yang akan dibangun ROOT: <12 digit commit>-<patch_set>-<hash patch>, sama dengan assets/rust-engine-id.txt
      di APK (dibaca dari --print-tag build-horizon-engine.sh).
  amber-compile-job.py status OUT JOB ENGINE LIB COMPILED.txt [IDS.txt]
      menulis OUT (status.json): job, engine, sha256, ukuran, dan mod PEMAIN di dalam pustaka (IDS.txt dari `check`; tanpa
      itu: isi COMPILED.txt dikurangi mod yang sudah ada di mesin APK).
  amber-compile-job.py explain MOD-LOG.txt
      ringkasan galat dari mod-log.txt untuk pemain (maksimal ~500 karakter).
"""
import hashlib
import importlib.util
import json
import pathlib
import re
import struct
import subprocess
import sys
import tempfile
import tomllib
import zipfile

MAX_BUNDLES = 8
MAX_BODY = 8 << 20
ENGINE_ID = re.compile(r"[0-9a-f]{12}-[a-z0-9]{1,20}-[0-9a-f]{8}\Z")
ID = re.compile(r"[a-z0-9_]{1,64}\Z")
ANSI = re.compile(r"\x1b\[[0-9;]*[A-Za-z]")


class Stop(Exception):
    pass


def split(body_file, folder):
    data = pathlib.Path(body_file).read_bytes()
    if not data or len(data) > MAX_BODY:
        raise Stop("badan permintaan kosong atau terlalu besar")
    folder = pathlib.Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    at, count = 0, 0
    while at < len(data):
        if at + 4 > len(data) or count >= MAX_BUNDLES:
            raise Stop("susunan berkas tidak sah")
        (size,) = struct.unpack_from(">I", data, at)
        at += 4
        if size < 30 or at + size > len(data) or data[at:at + 4] != b"PK\x03\x04":
            raise Stop("berkas bukan zip .hnmod")
        count += 1
        (folder / f"{count:02d}.hnmod").write_bytes(data[at:at + size])
        at += size
    return count


def community_module(root):
    spec = importlib.util.spec_from_file_location("community_mods", pathlib.Path(root) / "scripts" / "community-mods.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def lock_names(lock_file):
    lock = tomllib.loads(pathlib.Path(lock_file).read_text(encoding="utf-8"))
    return {p["name"] for p in lock.get("package", [])}


def crate_dependencies(crate_dir):
    """Nama asli (package=) semua dependensi di semua Cargo.toml bundel, termasuk tabel target."""
    found = set()
    for manifest in pathlib.Path(crate_dir).rglob("Cargo.toml"):
        data = tomllib.loads(manifest.read_text(encoding="utf-8"))
        tables = [data] + list(data.get("target", {}).values())
        for table in tables:
            for name, spec in table.get("dependencies", {}).items():
                found.add(spec.get("package", name) if isinstance(spec, dict) else name)
    return found


def bundled_ids(root):
    """Id dari mod yang sudah ada di mesin APK: mod bawaan (native_mods=) dan mod komunitas."""
    root = pathlib.Path(root)
    ids = set()
    try:
        for line in (root / "horizon-engine.properties").read_text(encoding="utf-8").splitlines():
            if line.startswith("native_mods="):
                ids.update(line.split("=", 1)[1].split())
    except OSError:
        pass
    for existing in sorted((root / "community-mods").glob("*.hnmod")):
        try:
            with zipfile.ZipFile(existing) as z:
                ids.add(json.loads(z.read("horizon-native.json"))["id"])
        except (OSError, KeyError, ValueError, zipfile.BadZipFile):
            continue
    return ids


def check(folder, root, lock_file):
    root = pathlib.Path(root)
    module = community_module(root)
    known = lock_names(lock_file)
    reserved = bundled_ids(root)
    ids = []
    with tempfile.TemporaryDirectory() as tmp:
        for archive in sorted(pathlib.Path(folder).glob("*.hnmod")):
            try:
                mod_id = module.unpack(archive, pathlib.Path(tmp), reserved)
            except (module.Rejected, OSError, ValueError, KeyError, tomllib.TOMLDecodeError, UnicodeDecodeError) as error:
                raise Stop(f"mod ditolak ({archive.name}): {error}") from error
            except Exception as error:  # zip rusak dan sejenisnya
                raise Stop(f"mod tidak terbaca ({archive.name}): {type(error).__name__}") from error
            missing = sorted(d for d in crate_dependencies(pathlib.Path(tmp) / mod_id) if d not in known)
            if missing:
                raise Stop(
                    f"mod '{mod_id}' memakai crate yang belum ada di mesin: {', '.join(missing[:5])}. "
                    "Layanan publik hanya menerima crate yang sudah dipakai mesin."
                )
            reserved.add(mod_id)
            ids.append(mod_id)
    pathlib.Path(folder, "ids.txt").write_text("\n".join(ids) + "\n", encoding="utf-8")
    return ids


def engine_id(root):
    out = subprocess.run(
        ["bash", str(pathlib.Path(root) / "scripts" / "build-horizon-engine.sh"), "--print-tag"],
        check=True, capture_output=True, text=True,
    ).stdout.strip().splitlines()[-1]
    m = re.match(r"rust-engine-([0-9a-f]{12})-([a-z0-9]{1,20})-([0-9a-f]{8})(?:-|\Z)", out)
    if not m:
        raise Stop(f"tag mesin tidak dikenal: {out}")
    return "-".join(m.groups())


def status(out, job, engine, lib, compiled, ids_file=None):
    if not re.fullmatch(r"[0-9a-f]{24}", job) or not ENGINE_ID.match(engine):
        raise Stop("job atau id mesin tidak sah")
    data = pathlib.Path(lib).read_bytes()
    if data[:4] != b"\x7fELF" or data[18:20] != b"\xb7\x00":
        raise Stop("pustaka bukan ELF arm64")
    inside = pathlib.Path(compiled).read_text(encoding="utf-8").split()
    if not inside or not all(ID.match(m) for m in inside):
        raise Stop("daftar mod terkompilasi kosong atau tidak sah")
    # Yang dicatat adalah mod PEMAIN (di luar mod yang sudah ada di mesin APK): itu yang dilihat mesin sebagai
    # "mod native yang masuk build ini", sama seperti layanan Starling (build.json).
    if ids_file:
        wanted = pathlib.Path(ids_file).read_text(encoding="utf-8").split()
    else:
        taken = bundled_ids(pathlib.Path(__file__).resolve().parent.parent)
        wanted = [m for m in inside if m not in taken]
    mods = [m for m in wanted if m in inside]
    if not mods or len(mods) != len(wanted) or not all(ID.match(m) for m in mods):
        raise Stop("mod pemain tidak ada di dalam pustaka")
    pathlib.Path(out).write_text(
        json.dumps({"job": job, "engine": engine, "sha256": hashlib.sha256(data).hexdigest(), "size": len(data), "mods": mods}),
        encoding="utf-8",
    )


def explain(log_file):
    try:
        text = ANSI.sub("", pathlib.Path(log_file).read_text(encoding="utf-8", errors="replace"))
    except OSError:
        return "Build gagal sebelum mod sempat dikompilasi."
    lines = [l.strip() for l in text.splitlines() if re.match(r"(error|Error|ERROR)|native_mods:|panicked", l)]
    # Baris "error: could not compile" tidak berguna sendirian; yang berguna ada di baris sebelum dan sesudahnya.
    useful = [l for l in lines if "could not compile" not in l and "aborting due to" not in l]
    chosen = useful[:6] or lines[:3]
    message = " | ".join(chosen) if chosen else "Build gagal tanpa pesan galat yang jelas."
    return message[:500]


def main(argv):
    try:
        if len(argv) == 4 and argv[1] == "split":
            print(split(argv[2], argv[3]))
        elif len(argv) == 5 and argv[1] == "check":
            print("\n".join(check(argv[2], argv[3], argv[4])))
        elif len(argv) == 3 and argv[1] == "engine-id":
            print(engine_id(argv[2]))
        elif len(argv) in (7, 8) and argv[1] == "status":
            status(*argv[2:])
        elif len(argv) == 3 and argv[1] == "explain":
            print(explain(argv[2]))
        else:
            print(__doc__, file=sys.stderr)
            return 1
    except Stop as error:
        print(str(error), file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.dont_write_bytecode = True
    sys.exit(main(sys.argv))
