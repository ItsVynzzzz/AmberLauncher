#!/usr/bin/env python3
"""Catatan changelog untuk Discord: isi pesan webhook (embed) dan pesan commit.

Sumbernya sama dengan catatan rilis: changelog/entries/*.txt (format di changelog/README.md).
Pilih satu sumber catatan:

  --staged        catatan yang baru ditambahkan di index git (patch yang baru diterapkan, belum di-commit)
  --added-in REV  catatan yang ditambahkan oleh commit REV (mis. HEAD)
  --since TAG     semua catatan yang belum ada di tag TAG (kosong = semuanya), seperti catatan rilis

Pilih satu keluaran:

  --out BERKAS       tulis JSON untuk webhook Discord (kirim dengan curl)
  --commit-message   cetak pesan commit: judul satu baris yang informatif + daftar butir

Hanya pustaka standar Python. Kode keluar 3 bila tidak ada catatan, supaya workflow bisa melewati
langkahnya tanpa dianggap gagal.
"""
import argparse
import datetime
import importlib.util
import json
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("release_notes", os.path.join(HERE, "release-notes.py"))
rn = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rn)

EMPTY = rn.EMPTY
JUDUL = re.compile(r"^#\s*judul\s*:\s*(.+?)\s*$", re.I | re.M)
KIND_TITLE = {
    "id": {"new": "Baru", "improve": "Peningkatan", "fix": "Perbaikan"},
    "en": {"new": "New", "improve": "Improved", "fix": "Fixed"},
}
MORE = {"id": "+%d perubahan lain, selengkapnya di halaman Release",
        "en": "+%d more changes on the release page"}
SUMMARY = {"id": "%d perubahan: %s", "en": "%d changes: %s"}
KIND_COUNT = {
    "id": {"new": "baru", "improve": "peningkatan", "fix": "perbaikan"},
    "en": {"new": "new", "improve": "improved", "fix": "fixed"},
}
EMOJI = {"new": "✨", "improve": "🔧", "fix": "🐞"}
# Pesan Discord sengaja ringkas supaya sekali lihat terbaca di HP: tiap butir hanya judulnya (kalimat pertama,
# dipotong sebelum titik dua), dan tiap bagian dibatasi. Isi lengkap ada di halaman Release.
CARD_NAME = {"id": {"rilis": "AmberLauncher %s", "uji": "Nightly %s"},
             "en": {"rilis": "AmberLauncher %s", "uji": "Nightly build %s"}}
CARD_FOOT = {"id": {"rilis": "Rilis", "uji": "Nightly, bukan rilis stabil"},
             "en": {"rilis": "Release", "uji": "Nightly, not a stable release"}}
HEAD_LIMIT = 100
MAX_PER_KIND = {"new": 5, "improve": 3, "fix": 4}
SUMMARY_FROM = 7        # ringkasan jumlah di paling atas baru muncul bila perubahannya lebih banyak dari ini
DESC_LIMIT = 3600       # batas Discord untuk deskripsi embed 4096; sisakan ruang
COLOR = 0xFFBF00        # kuning amber


def git(*args):
    r = subprocess.run(["git", *args], capture_output=True, text=True)
    return r.stdout.splitlines() if r.returncode == 0 else []


def files_for(args):
    d = args.entries
    if args.staged:
        paths = git("diff", "--cached", "--name-only", "--diff-filter=A", "--", d)
    elif args.added_in:
        paths = git("diff-tree", "--no-commit-id", "--name-only", "-r", "--diff-filter=A", args.added_in, "--", d)
    else:
        return [os.path.join(d, n) for n in rn.entry_files(d, args.since)]
    return sorted(p for p in paths if p.endswith(".txt") and os.path.isfile(p))


def load(paths, lang):
    """-> (butir [(jenis, teks)], judul pertama atau None). Bahasa kosong memakai Inggris, lalu Indonesia."""
    items, title = [], None
    for p in paths:
        with open(p, encoding="utf-8") as f:
            text = f.read()
        if title is None:
            m = JUDUL.search(text)
            if m:
                title = m.group(1)
        entry = rn.parse_entry(text)
        items += entry.get(lang) or entry.get("en") or entry.get("id") or []
    return items, title


CLAUSE_STARTERS = {"jadi", "sehingga", "supaya", "agar", "karena", "tanpa", "bukan", "tetapi", "tapi", "namun", "so", "because", "instead", "without", "but"}
ABBREVIATIONS = ("mis.", "dll.", "dsb.", "dst.", "yg.", "dgn.", "no.", "e.g.", "i.e.", "etc.", "vs.")


def first_sentence(text):
    """Kalimat pertama; titik setelah singkatan (mis., dll., ...) tidak dianggap akhir kalimat."""
    for m in re.finditer(r"(?<=[.!?])\s", text):
        if text[:m.start()].lower().endswith(ABBREVIATIONS):
            continue
        return text[:m.start()]
    return text


def short(text, limit):
    text = " ".join(text.split())
    first = first_sentence(text)
    if len(first) <= limit:
        return first.rstrip(".")
    cut = first[:limit].rsplit(" ", 1)[0].rstrip(",;:- ")
    return cut + "…"


def headline(text, limit=HEAD_LIMIT):
    """Judul satu butir untuk Discord: kalimat pertama, dipotong sebelum titik dua bila bagian depannya sudah cukup
    jelas ("Fitur X: rinciannya..." menjadi "Fitur X"), dan dipotong di batas kata bila masih terlalu panjang."""
    text = " ".join(text.split())
    first = first_sentence(text)
    front = first.split(": ", 1)[0]
    head = front if ": " in first and len(front) >= 24 else first
    head = head.rstrip(".")
    if len(head) <= limit:
        return head
    # Lebih enak dipotong di koma bila yang sesudahnya anak kalimat penjelas ("..., jadi lebih hemat"), karena bagian
    # depannya sudah utuh. Koma dalam daftar ("A, B, C") tidak dipotong supaya tidak menggantung.
    comma = head[:limit + 1].rfind(", ")
    if comma >= limit // 2:
        after = head[comma + 2:].split(" ", 1)[0].lower()
        if after in CLAUSE_STARTERS:
            return head[:comma]
    cut = head[:limit].rsplit(" ", 1)[0].rstrip(",;:- ")
    if cut.count("(") > cut.count(")"):
        # Jangan berhenti di dalam tanda kurung yang belum tertutup: buang kurung itu dan isinya
        cut = cut[:cut.rfind("(")].rstrip(",;:- ")
    return cut + "…"


def commit_message(items, title):
    head = title or short(items[0][1], 56)
    return "Terapkan patch: %s (build lolos)\n\n%s\n" % (head, "\n".join("- " + t for _, t in items))


def embed(items, lang, version, jenis, url, commit):
    titles = KIND_TITLE.get(lang, KIND_TITLE["en"])
    counts = KIND_COUNT.get(lang, KIND_COUNT["en"])
    blocks, shown = [], 0
    total = len(items)
    for kind in ("new", "improve", "fix"):
        lines = []
        for k, t in items:
            if k != kind:
                continue
            if len(lines) >= MAX_PER_KIND[kind]:
                break
            lines.append("• " + headline(t))
        if lines:
            blocks.append("%s **%s**\n%s" % (EMOJI[kind], titles[kind], "\n".join(lines)))
            shown += len(lines)
    desc = "\n\n".join(blocks)
    hidden = total - shown
    if hidden > 0:
        more = (MORE.get(lang) or MORE["en"]) % hidden
        desc += "\n\n" + ("[%s](%s)" % (more, url) if url else more)
    if total >= SUMMARY_FROM:
        parts = ["%d %s" % (n, counts[k]) for k in ("new", "improve", "fix")
                 for n in [sum(1 for kk, _ in items if kk == k)] if n]
        desc = "**" + (SUMMARY.get(lang) or SUMMARY["en"]) % (total, " · ".join(parts)) + "**\n\n" + desc
    if len(desc) > DESC_LIMIT:
        desc = desc[:DESC_LIMIT].rsplit("\n", 1)[0]
    names = CARD_NAME.get(lang, CARD_NAME["en"])
    foots = CARD_FOOT.get(lang, CARD_FOOT["en"])
    name, foot = names[jenis] % version, foots[jenis]
    if commit:
        foot += " · commit " + commit
    card = {
        "title": name[:256],
        "description": desc,
        "color": COLOR,
        "footer": {"text": foot[:2048]},
        "timestamp": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"),
    }
    if url:
        card["url"] = url
    return {"username": "AmberLauncher", "allowed_mentions": {"parse": []}, "embeds": [card]}


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    src = ap.add_mutually_exclusive_group(required=True)
    src.add_argument("--staged", action="store_true")
    src.add_argument("--added-in", metavar="REV")
    src.add_argument("--since", metavar="TAG", help="kosong = semua catatan")
    ap.add_argument("--entries", default="changelog/entries")
    ap.add_argument("--lang", default="en", help="bahasa pesan Discord: en (bawaan) atau id")
    ap.add_argument("--version", default="")
    ap.add_argument("--jenis", choices=["rilis", "uji"], default="uji")
    ap.add_argument("--url", default="")
    ap.add_argument("--commit", default="")
    out = ap.add_mutually_exclusive_group(required=True)
    out.add_argument("--out", metavar="BERKAS")
    out.add_argument("--commit-message", action="store_true")
    a = ap.parse_args(argv)

    # Pesan Discord memakai --lang (bawaan Inggris); judul commit tetap Indonesia seperti judul di catatan
    items, title = load(files_for(a), "id" if a.commit_message else a.lang)
    if not items:
        print("Tidak ada catatan baru.", file=sys.stderr)
        return EMPTY
    if a.commit_message:
        sys.stdout.write(commit_message(items, title))
    else:
        data = embed(items, a.lang, a.version, a.jenis, a.url, a.commit)
        rn.write_atomic(a.out, json.dumps(data, ensure_ascii=False) + "\n")
        print("Pesan Discord: %d butir." % len(items), file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
