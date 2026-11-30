#!/usr/bin/env python3
"""Pemasang mod native Amber: menyisipkan bundel mod (horizon-mixin.toml) ke sumber mesin sebelum dikompilasi.

    amber-mixins.py SOURCE MODS

SOURCE adalah salinan kerja sumber mesin (diubah di tempat), MODS berisi <mod>/horizon-mixin.toml yang sudah
disesuaikan packaging/android/native_mod_adapt.py milik sumber. Tulisan sendiri, hanya pustaka standar Python:
membaca manifes yang terbuka di bundel dan menyunting teks Rust. Yang didukung: [[crate]], [[module]],
[[injection]] HEAD (biasa dan cancellable), RETURN, MODIFY_ARG, hook bernama (fungsi native_<hook>), dan
[[bridge]] GET (hanya diperiksa bahwa pengaksesnya sudah ada). Apa pun yang lain menghentikan dengan galat yang
menyebut modnya, supaya build bisa membuang mod itu saja.
"""
import functools
import pathlib
import re
import shutil
import sys
import tomllib


class MixinError(Exception):
    pass


TOKEN = re.compile(
    r"""(?P<line>//[^\n]*)
      |(?P<block>/\*)
      |(?<![A-Za-z0-9_])(?:br|cr|r)(?P<hashes>\#*)"
      |(?P<string>"(?:\\.|[^"\\])*")
      |(?P<char>'(?:\\(?:u\{[0-9a-fA-F_]+\}|x[0-9a-fA-F]{2}|.)|[^\\'\n])')""",
    re.S | re.X,
)


def spaces(part):
    return re.sub(r"[^\n]", " ", part)


@functools.lru_cache(maxsize=256)
def mask(text):
    """Teks sepanjang aslinya dengan isi komentar, string, dan char diganti spasi (baris baru tetap)."""
    out, done = [], 0
    at = 0
    while m := TOKEN.search(text, at):
        a, b = m.start(), m.end()
        if m.group("line") is not None:
            keep = (a, b)
        elif m.group("block") is not None:
            depth = 1
            for edge in re.compile(r"/\*|\*/").finditer(text, b):
                depth += 1 if edge.group() == "/*" else -1
                if not depth:
                    b = edge.end()
                    break
            keep = (a, b)
        elif m.group("hashes") is not None:
            end = text.find('"' + m.group("hashes"), b)
            if end < 0:
                raise MixinError("string mentah tidak ditutup")
            keep = (b, end)
            b = end + 1 + len(m.group("hashes"))
        else:
            keep = (a + 1, b - 1)
        out.append(text[done:keep[0]])
        out.append(spaces(text[keep[0]:keep[1]]))
        done, at = keep[1], b
    out.append(text[done:])
    return "".join(out)


@functools.lru_cache(maxsize=256)
def pairs(masked):
    """Posisi kurung buka -> kurung tutup."""
    found, stacks = {}, {"{": [], "(": [], "[": []}
    for m in re.finditer(r"[{}()\[\]]", masked):
        c = m.group()
        if c in stacks:
            stacks[c].append(m.start())
        else:
            stack = stacks[{"}": "{", ")": "(", "]": "["}[c]]
            if stack:
                found[stack.pop()] = m.start()
    return found


def closing(masked, at):
    """Indeks penutup pasangan kurung yang dibuka di `at`."""
    try:
        return pairs(masked)[at]
    except KeyError:
        raise MixinError("kurung tidak berpasangan") from None


def skip_angles(masked, i):
    depth = 0
    while i < len(masked):
        if masked[i] == "<":
            depth += 1
        elif masked[i] == ">" and masked[i - 1] != "-":
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    raise MixinError("generik tidak ditutup")


@functools.lru_cache(maxsize=512)
def blocks(masked, keyword):
    """(awal, kurung buka, kurung tutup, kepala) tiap blok `impl ...` atau `mod x`."""
    found = []
    for m in re.finditer(r"(?m)^[ \t]*(?:(?:pub(?:\([^)]*\))?|unsafe)[ \t]+)*" + keyword + r"\b", masked):
        i = m.end()
        depth = 0
        while i < len(masked):
            c = masked[i]
            if c in "([":
                depth += 1
            elif c in ")]":
                depth -= 1
            elif depth == 0 and c in "{;":
                break
            i += 1
        if i < len(masked) and masked[i] == "{":
            found.append((m.start(), i, closing(masked, i), masked[m.end():i]))
    return found


def impl_type(head):
    """(nama tipe yang di-impl-kan, nama trait atau None), tanpa jalur dan generik."""
    head = head.strip()
    if head.startswith("<"):
        head = head[skip_angles(head, 0):].strip()
    head = re.split(r"\bwhere\b", head)[0]
    parts = re.split(r"\bfor\b(?!\s*<)", head)
    trait = parts[0].split("<")[0].strip().split("::")[-1] if len(parts) > 1 else None
    name = parts[-1].strip().lstrip("&")
    name = name.split("<")[0].strip()
    return name.split("::")[-1], trait


class Fn:
    def __init__(self, brace, end, ret):
        self.brace, self.end, self.ret = brace, end, ret


def find_fns(text, owner, name):
    masked = mask(text)
    impls = blocks(masked, "impl")
    mods = blocks(masked, "mod")
    traits = blocks(masked, "trait")
    found = []
    for m in re.finditer(r"\bfn\s+" + re.escape(name) + r"\b", masked):
        inside = [b for b in impls if b[1] < m.start() < b[2]]
        if owner:
            if not inside:
                continue
            wanted, _, wanted_trait = owner.partition(" as ")
            if impl_type(inside[-1][3]) != (wanted, wanted_trait or None):
                continue
            outer = inside[-1][1]
        else:
            if inside or any(b[1] < m.start() < b[2] for b in traits):
                continue
            outer = -1
        # Fungsi di dalam fungsi lain bukan sasaran: kedalaman kurung harus tepat satu di bawah blok pemiliknya.
        between = masked[outer + 1:m.start()]
        enclosing_mods = [b for b in mods if b[1] < m.start() < b[2]]
        if owner:
            if between.count("{") != between.count("}"):
                continue
        elif between.count("{") - between.count("}") != len(enclosing_mods):
            continue
        if enclosing_mods:
            if any("test" in text[max(0, b[0] - 80):b[0]] for b in enclosing_mods):
                continue
            raise MixinError(f"{name} ada di modul sebaris, belum didukung")
        i = m.end()
        while masked[i].isspace():
            i += 1
        if masked[i] == "<":
            i = skip_angles(masked, i)
        while masked[i] != "(":
            i += 1
        i = closing(masked, i) + 1
        depth, j = 0, i
        while j < len(masked):
            c = masked[j]
            if c in "([":
                depth += 1
            elif c in ")]":
                depth -= 1
            elif depth == 0 and c in "{;":
                break
            j += 1
        if masked[j] != "{":
            continue
        tail = re.split(r"\bwhere\b", text[i:j])[0].strip()
        ret = tail[2:].strip() if tail.startswith("->") else ""
        found.append(Fn(j, closing(masked, j), ret))
    return found


def crate_dir(source, crate):
    if crate in ("horizon_client", "horizon_client_lib"):
        return source / "crates/horizon-client/src"
    path = source / "crates" / crate.replace("_", "-") / "src"
    if not path.is_dir():
        raise MixinError(f"crate {crate} tidak ada")
    return path


def split_target(target):
    """horizon_x::a::b::Tipe<'_>::fungsi -> (crate, [a, b], pemilik atau None, fungsi).

    `a::<Tipe as Trait>::fungsi` menghasilkan pemilik "Tipe as Trait"."""
    trait = None
    if m := re.match(r"^(.*?)::<(.+) as ([\w:]+(?:<.*>)?)>::(\w+)$", target):
        prefix, kind, trait, name = m.groups()
        target = f"{prefix}::{kind.split('<')[0]}::{name}"
        trait = trait.split("<")[0].split("::")[-1]
    flat = target
    while flat != (flat := re.sub(r"<[^<>]*>", "", flat)):
        pass
    if "<" in flat or " " in flat:
        raise MixinError(f"bentuk sasaran belum didukung: {target}")
    parts = flat.split("::")
    crate, rest, name = parts[0], parts[1:-1], parts[-1]
    owner = rest.pop() if rest and rest[-1][:1].isupper() else None
    if trait:
        owner = f"{owner} as {trait}"
    return crate, rest, owner, name


def module_file(root, crate, modules):
    if not modules:
        return root / ("client_lib.rs" if crate == "horizon_client_lib" else "lib.rs")
    base = root.joinpath(*modules)
    for candidate in (base.with_suffix(".rs"), base / "mod.rs"):
        if candidate.is_file():
            return candidate
    return None


def locate(source, target):
    """Berkas dan nama fungsi sasaran; mencari di seluruh crate bila tidak ada di berkas modulnya."""
    crate, modules, owner, name = split_target(target)
    root = crate_dir(source, crate)
    first = module_file(root, crate, modules)
    if first and first.is_file() and find_fns(first.read_text(encoding="utf-8"), owner, name):
        return first, owner, name
    hits = []
    for path in sorted(root.rglob("*.rs")):
        if "amber_mods" in path.parts:
            continue
        text = path.read_text(encoding="utf-8")
        if re.search(r"\bfn\s+" + re.escape(name) + r"\b", text) and find_fns(text, owner, name):
            hits.append(path)
    if len(hits) != 1:
        raise MixinError(f"sasaran {target}: {len(hits)} berkas cocok")
    return hits[0], owner, name


def hook_target(source, hook):
    name = f"native_{hook}"
    pattern = re.compile(r"\bfn\s+" + name + r"\b")
    hits = [p for p in sorted((source / "crates").rglob("*.rs"))
            if "amber_mods" not in p.parts and (t := p.read_text(encoding="utf-8")) and pattern.search(t)
            and pattern.search(mask(t))]
    if len(hits) != 1:
        raise MixinError(f"hook {hook}: {len(hits)} berkas mendefinisikan {name}")
    text = hits[0].read_text(encoding="utf-8")
    for owner in (None, "Game"):
        if find_fns(text, owner, name):
            return hits[0], owner, name
    raise MixinError(f"hook {hook}: {name} tidak ditemukan")


def slug(value):
    return re.sub(r"[^A-Za-z0-9_]", "_", value)


def entry_function(text, wanted):
    """(nama, posisi `fn`) fungsi tingkat atas pertama di berkas pembantu yang jumlah parameternya `wanted`."""
    masked = mask(text)
    for m in re.finditer(r"\bfn\s+(\w+)", masked):
        before = masked[:m.start()]
        if before.count("{") != before.count("}"):
            continue
        i = m.end()
        while masked[i].isspace():
            i += 1
        if masked[i] == "<":
            i = skip_angles(masked, i)
        while masked[i] != "(":
            i += 1
        end = closing(masked, i)
        # Koma di dalam generik (HashMap<A, B>) bukan pemisah parameter: kosongkan isinya dulu.
        params = masked[i + 1:end].replace("->", "  ")
        previous = None
        while previous != params:
            previous, params = params, re.sub(r"<[^<>]*>", "_", params)
        probe = "(" + params + ")"
        if len(split_args(probe, probe, 1, len(probe) - 1)) == wanted:
            return m.group(1), m.start()
    raise MixinError(f"tidak ada fungsi dengan {wanted} parameter")


def declare(target_file, mod_id, name, source_file, visibility=""):
    """Menyalin source_file ke sebelah target_file dan mendaftarkannya sebagai modul anak."""
    folder = target_file.parent / "amber_mods" / mod_id
    folder.mkdir(parents=True, exist_ok=True)
    copy = folder / f"{name}__{target_file.stem}.rs"
    shutil.copyfile(source_file, copy)
    relative = copy.relative_to(target_file.parent).as_posix()
    with target_file.open("a", encoding="utf-8") as out:
        out.write(f'\n#[path = "{relative}"]\n{visibility + " " if visibility else ""}mod {name};\n')
    return copy


def call_args(injection, value=None):
    args = []
    for binding in injection.get("bindings", []):
        expr = binding["value"]
        if "$value" in expr:
            if value is None:
                raise MixinError("$value dipakai di luar RETURN/MODIFY_ARG")
            expr = expr.replace("$value", value)
        args.append(expr)
    return ", ".join(args)


def split_args(masked, text, start, end):
    spans, depth, last = [], 0, start
    for i in range(start, end):
        c = masked[i]
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        elif c == "," and depth == 0:
            spans.append((last, i))
            last = i + 1
    if text[last:end].strip():
        spans.append((last, end))
    return spans


def modify_arg(text, fn, injection, helper):
    masked = mask(text)
    selector = injection["selector"]
    pattern = re.compile(r"(?<![A-Za-z0-9_])" + re.escape(selector) + r"\s*\(")
    hits = list(pattern.finditer(masked, fn.brace, fn.end))
    if len(hits) < injection.get("require", 1):
        raise MixinError(f"MODIFY_ARG {selector}: hanya {len(hits)} panggilan")
    if "ordinal" in injection:
        hits = [hits[injection["ordinal"]]]
    for hit in reversed(hits):
        opening = hit.end() - 1
        spans = split_args(masked, text, opening + 1, closing(masked, opening))
        a, b = spans[injection["argument"]]
        original = text[a:b].strip()
        lead = text[a:b][: len(text[a:b]) - len(text[a:b].lstrip())]
        text = f"{text[:a]}{lead}{helper}({call_args(injection, original)}){text[b:]}"
    return text


def apply(source, mods):
    bundles = []
    for manifest in sorted(mods.glob("*/horizon-mixin.toml")):
        data = tomllib.loads(manifest.read_text(encoding="utf-8"))
        known = {"mod", "compatibility", "module", "injection", "bridge", "crate"}
        extra = set(data) - known
        if extra:
            raise MixinError(f"mod {manifest.parent.name}: bagian manifes belum didukung: {sorted(extra)}")
        bundles.append((data.get("mod", {}).get("priority", 1000), manifest.parent.name, manifest.parent, data))
    bundles.sort(key=lambda b: (b[0], b[1]))

    planned = {}  # (berkas, pemilik, fungsi) -> [(prioritas, urutan, injeksi, modul pembantu, mod)]
    order = 0
    for priority, mod_id, folder, data in bundles:
        try:
            for crate in data.get("crate", []):
                origin = folder / crate["path"]
                package = tomllib.loads((origin / "Cargo.toml").read_text(encoding="utf-8"))["package"]["name"]
                dest = f"amber-mod-{mod_id}-{crate['id']}"
                shutil.copytree(origin, source / "crates" / dest)
                users = ["horizon-client", crate.get("dependent", "horizon-client")]
                for user in dict.fromkeys(users):
                    manifest = source / "crates" / user / "Cargo.toml"
                    text = manifest.read_text(encoding="utf-8")
                    line = f'{package} = {{ path = "../{dest}" }}\n'
                    text, count = re.subn(r"(?m)^\[dependencies\]\n", lambda m: m.group(0) + line, text, count=1)
                    if not count:
                        raise MixinError(f"{user}/Cargo.toml tidak punya [dependencies]")
                    manifest.write_text(text, encoding="utf-8")
            if (folder / "data").is_dir():
                # Dibaca modul lewat horizon_client::native_data!(id, berkas).
                shutil.copytree(folder / "data", source / "native-data" / data["mod"]["id"], dirs_exist_ok=True)
            for module in data.get("module", []):
                target = source / module["file"]
                if not target.is_file():
                    raise MixinError(f"modul {module['name']}: {module['file']} tidak ada")
                declare(target, mod_id, module["name"], folder / module["source"], module.get("visibility", ""))
            for bridge in data.get("bridge", []):
                if bridge["kind"] != "GET":
                    raise MixinError(f"bridge {bridge['kind']} belum didukung")
                crate, _, _, _ = split_target(bridge["target"] + "::x")
                pattern = re.compile(r"pub fn " + re.escape(bridge["member"]) + r"\(&self\)")
                if not any(pattern.search(p.read_text(encoding="utf-8")) for p in crate_dir(source, crate).rglob("*.rs")):
                    raise MixinError(f"bridge {bridge['id']}: pengakses {bridge['member']} tidak ada di sumber")
            for injection in data.get("injection", []):
                order += 1
                if injection["kind"] not in ("HEAD", "RETURN", "MODIFY_ARG"):
                    raise MixinError(f"jenis {injection['kind']} belum didukung")
                if injection["kind"] == "RETURN" and injection.get("cancellable"):
                    raise MixinError("RETURN cancellable belum didukung")
                if "hook" in injection:
                    path, owner, name = hook_target(source, injection["hook"])
                else:
                    path, owner, name = locate(source, injection["target"])
                helper = f"amber_{slug(mod_id)}_{slug(injection['id'])}"
                copy = declare(path, mod_id, helper, folder / injection["helper"])
                code = copy.read_text(encoding="utf-8")
                # Di jalur `super::`/`self::`, pembantu menganggap dirinya berada di modul sasaran.
                masked = mask(code)
                for m in reversed(list(re.finditer(r"(?<![A-Za-z0-9_:])(super|self)::", masked))):
                    code = code[:m.start()] + ("super::super::" if m.group(1) == "super" else "super::") + code[m.end():]
                entry, at = entry_function(code, len(injection.get("bindings", [])))
                head = re.sub(r"pub(?:\([^)]*\))?\s+$", "", code[:at])
                code = head + "pub(super) " + code[at:]
                # Pembantu ditulis seolah berada di modul sasarannya, jadi nama-nama di sana harus terlihat.
                attrs = re.match(r"(?:[ \t]*(?://[^\n]*)?\n)*(?:#!\[[^\n]*\]\n)*", code).end()
                code = code[:attrs] + "#[allow(unused_imports)]\nuse super::*;\n" + code[attrs:]
                copy.write_text(code, encoding="utf-8")
                rank = injection.get("priority", priority)
                planned.setdefault((path, owner, name), []).append(
                    (rank, order, injection, f"{helper}::{entry}", mod_id))
        except (MixinError, KeyError, OSError, IndexError) as error:
            raise MixinError(f"mod {mod_id}: {error}") from error

    total = 0
    for (path, owner, name), injections in planned.items():
        injections.sort(key=lambda item: (item[0], item[1]))
        blame = injections[0][4]  # mod yang disebut di galat: yang sedang dipasang, supaya yang lain tidak ikut dibuang
        try:
            text = path.read_text(encoding="utf-8")
            count = len(find_fns(text, owner, name))
            if not count:
                raise MixinError("fungsi tidak ditemukan")
            # Dari belakang supaya posisi yang lebih awal tidak bergeser (varian cfg dari fungsi yang sama).
            for index in range(count - 1, -1, -1):
                for _, _, injection, helper, blame in injections:
                    if injection["kind"] == "MODIFY_ARG":
                        text = modify_arg(text, find_fns(text, owner, name)[index], injection, helper)
                fn = find_fns(text, owner, name)[index]
                head, tail = [], []
                for _, _, injection, helper, blame in injections:
                    kind = injection["kind"]
                    if kind == "HEAD" and injection.get("cancellable"):
                        head.append(f"if let ::core::ops::ControlFlow::Break(__amber_break) = "
                                    f"{helper}({call_args(injection)}) {{ return __amber_break; }}")
                    elif kind == "HEAD":
                        head.append(f"{helper}({call_args(injection)});")
                    elif kind == "RETURN":
                        tail.append(f"let __amber_value = {helper}({call_args(injection, '__amber_value')});")
                body = text[fn.brace + 1:fn.end]
                if tail:
                    typed = f"-> {fn.ret} " if fn.ret and "&" not in fn.ret and "'" not in fn.ret \
                        and not fn.ret.startswith("impl ") else ""
                    body = (f"\n#[allow(clippy::redundant_closure_call)]\nlet __amber_value = (|| {typed}{{{body}}})();\n"
                            + "\n".join(tail) + "\n__amber_value\n")
                if head:
                    body = "\n" + "\n".join(head) + "\n" + body
                text = text[:fn.brace + 1] + body + text[fn.end:]
            path.write_text(text, encoding="utf-8")
            total += len(injections)
        except (MixinError, KeyError, IndexError) as error:
            raise MixinError(f"mod {blame}: {path.relative_to(source)} {name}: {error}") from error
    return len(bundles), total


def main():
    source, mods = pathlib.Path(sys.argv[1]).resolve(), pathlib.Path(sys.argv[2]).resolve()
    try:
        count, injections = apply(source, mods)
    except MixinError as error:
        sys.exit(f"error: {error}")
    print(f"amber-mixins: {count} mod, {injections} kaitan terpasang")


if __name__ == "__main__":
    main()
