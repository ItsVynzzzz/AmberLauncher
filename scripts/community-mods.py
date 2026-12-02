#!/usr/bin/env python3
"""Mod komunitas: tiap community-mods/*.hnmod menjadi bundel yang disisipkan amber-mixins.py ke mesin.

  community-mods.py unpack TUJUAN BAWAAN BERKAS.hnmod...
      membuka mixins/<id>/ tiap berkas ke TUJUAN/<id>; mencetak id yang berhasil, satu per baris.
      BAWAAN = id modul bawaan (dipisah spasi) yang tidak boleh dipakai ulang. Berkas yang ditolak hanya dilewati.
  community-mods.py register SUMBER ID...
      mod komunitas mati sampai dinyalakan (ditambahkan ke ANDROID_BUNDLED di salinan sumber).

Kode mod ikut dikompilasi di CI, jadi yang bisa menjalankan atau membaca sesuatu saat kompilasi ditolak
(build.rs, proc-macro, include!, env!, #[path], dependensi git atau path). Saat dipakai, kode mod berjalan di dalam
game seperti bagian mesin: hanya masukkan mod yang kamu percaya.
"""
import json
import pathlib
import re
import sys
import tomllib
import zipfile

ID = re.compile(r"[a-z0-9_]{1,64}\Z")
MAX_FILES = 512
MAX_BYTES = 64 << 20
SUFFIXES = {".rs", ".toml", ".json", ".wgsl", ".txt", ".md", ""}
COMPILE_TIME = re.compile(r"\b(?:include|include_str|include_bytes|env|option_env|asm|global_asm)\s*!|#\s*!?\s*\[\s*path\b")


class Rejected(Exception):
    pass


def check_cargo(text):
    data = tomllib.loads(text)
    package = data.get("package", {})
    if "build" in package or data.get("lib", {}).get("proc-macro") or "build-dependencies" in data:
        raise Rejected("crate memakai build script atau proc-macro")
    if "patch" in data or "replace" in data:
        raise Rejected("crate mengganti dependensi")
    tables = [data] + list(data.get("target", {}).values())
    for table in tables:
        if "build-dependencies" in table:
            raise Rejected("crate memakai build-dependencies")
        for name, spec in table.get("dependencies", {}).items():
            if isinstance(spec, dict) and {"git", "path", "registry", "workspace"} & set(spec):
                raise Rejected(f"dependensi {name} bukan dari crates.io")


def unpack(archive, dest_root, reserved):
    with zipfile.ZipFile(archive) as zipped:
        infos = [i for i in zipped.infolist() if not i.is_dir()]
        if len(infos) > MAX_FILES or sum(i.file_size for i in infos) > MAX_BYTES:
            raise Rejected("terlalu besar")
        try:
            meta = json.loads(zipped.read("horizon-native.json").decode("utf-8"))
            mod_id = meta["id"]
        except (KeyError, ValueError, UnicodeDecodeError) as error:
            raise Rejected("horizon-native.json tidak ada atau rusak") from error
        if meta.get("schema") != 1 or not isinstance(mod_id, str) or not ID.match(mod_id):
            raise Rejected("horizon-native.json tidak sah")
        if mod_id in reserved or (dest_root / mod_id).exists():
            raise Rejected(f"id {mod_id} sudah dipakai")

        prefix = f"mixins/{mod_id}/"
        files = {}
        for info in infos:
            if not info.filename.startswith(prefix):
                continue
            parts = info.filename[len(prefix):].split("/")
            if any(p in ("", ".", "..") or "\\" in p or ":" in p for p in parts):
                raise Rejected("path tidak aman")
            if parts[-1] == "build.rs" or pathlib.PurePosixPath(parts[-1]).suffix not in SUFFIXES:
                raise Rejected(f"berkas tidak didukung: {parts[-1]}")
            data = zipped.read(info)
            if parts[-1].endswith(".rs"):
                text = data.decode("utf-8")
                if COMPILE_TIME.search(text):
                    raise Rejected(f"{parts[-1]} membaca berkas atau variabel saat kompilasi")
                # nama yang tampil di game tidak membawa nama mesin lama
                data = re.sub(r'"Starling (?=[A-Z])', '"', text).encode("utf-8")
            elif parts[-1] == "Cargo.toml":
                check_cargo(data.decode("utf-8"))
            files["/".join(parts)] = data

        if "horizon-mixin.toml" not in files:
            raise Rejected(f"{prefix}horizon-mixin.toml tidak ada")
        manifest = tomllib.loads(files["horizon-mixin.toml"].decode("utf-8"))
        if manifest.get("mod", {}).get("id") != mod_id:
            raise Rejected("id di horizon-mixin.toml berbeda")
        # semua yang ditunjuk manifes harus ada di dalam bundel
        for crate in manifest.get("crate", []):
            path = pathlib.PurePosixPath(crate["path"])
            if path.is_absolute() or ".." in path.parts or f"{path}/Cargo.toml" not in files:
                raise Rejected("crate di manifes tidak ada di dalam bundel")
        for entry in manifest.get("module", []) + manifest.get("injection", []):
            for key in ("source", "helper"):
                name = entry.get(key)
                if isinstance(name, str) and name not in files:
                    raise Rejected(f"{name} tidak ada di dalam bundel")

    target = dest_root / mod_id
    for name, data in files.items():
        path = target / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
    return mod_id


def register(source, ids):
    path = source / "crates/horizon-client-render/src/mod_list.rs"
    text = path.read_text(encoding="utf-8")
    found = re.search(r"pub const ANDROID_BUNDLED: \[&str; (\d+)\] = \[\n", text)
    if not found:
        raise SystemExit("error: ANDROID_BUNDLED tidak ditemukan di mod_list.rs")
    extra = "".join(f'    "{mod_id}",\n' for mod_id in ids)
    head = f"pub const ANDROID_BUNDLED: [&str; {int(found.group(1)) + len(ids)}] = [\n"
    path.write_text(text[: found.start()] + head + extra + text[found.end():], encoding="utf-8")


def main(argv):
    if len(argv) >= 4 and argv[1] == "unpack":
        dest = pathlib.Path(argv[2])
        dest.mkdir(parents=True, exist_ok=True)
        reserved = set(argv[3].split())
        for archive in argv[4:]:
            try:
                print(unpack(archive, dest, reserved))
            except (Rejected, OSError, ValueError, KeyError, TypeError, AttributeError, zipfile.BadZipFile) as error:
                name = pathlib.Path(archive).name
                print(f"::warning title=Mod komunitas dilewati::{name}: {error}", file=sys.stderr)
        return 0
    if len(argv) >= 4 and argv[1] == "register" and all(ID.match(i) for i in argv[3:]):
        register(pathlib.Path(argv[2]), argv[3:])
        return 0
    print(__doc__, file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
