#!/usr/bin/env python3
"""Penjaga performa: membandingkan pengaturan performa di kode dengan perf/contract.txt.

Dijalankan otomatis oleh Gradle sebelum build (tugas verifyPerfContract). Bila ada nilai yang berbeda dari
kontrak, build GAGAL, sehingga sebuah patch tidak bisa mengubah pengaturan performa tanpa sengaja. Kalau
perubahannya memang disengaja, ubah barisnya di perf/contract.txt pada patch yang sama (itu meninggalkan jejak
yang terlihat di riwayat repo) dan tulis alasannya di catatan changelog patch itu.

Format perf/contract.txt: satu aturan per baris, dipisah ";;". Baris kosong dan baris berawalan # diabaikan.

  nilai;;berkas;;pola;;nilai-yang-diharapkan;;alasan
      pola regex dengan TEPAT satu grup tangkap; grup itu harus sama dengan nilai yang diharapkan.
  terlarang;;berkas-atau-folder/;;pola;;;;alasan
      pola tidak boleh muncul. Bila berkas berakhiran "/", semua .kt dan .java di bawahnya diperiksa.

Keluar dengan kode 0 bila semua cocok, 1 bila ada yang berbeda.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONTRACT = os.path.join(ROOT, "perf", "contract.txt")


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def source_files(rel):
    full = os.path.join(ROOT, rel)
    if not rel.endswith("/"):
        return [full]
    found = []
    for base, _dirs, files in os.walk(full):
        for name in files:
            if name.endswith((".kt", ".java")):
                found.append(os.path.join(base, name))
    return sorted(found)


def main():
    if not os.path.isfile(CONTRACT):
        print("perf-guard: perf/contract.txt tidak ada, pemeriksaan dilewati.")
        return 0
    problems = []
    checked = 0
    for number, raw in enumerate(read(CONTRACT).splitlines(), start=1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split(";;")
        if len(parts) != 5:
            problems.append(f"baris {number}: format salah (harus 5 bagian dipisah ';;'): {line[:80]}")
            continue
        kind, rel, pattern, expected, why = (p.strip() for p in parts)
        checked += 1
        try:
            regex = re.compile(pattern, re.MULTILINE)
        except re.error as e:
            problems.append(f"baris {number}: pola regex rusak ({e}): {pattern}")
            continue
        if kind == "nilai":
            path = os.path.join(ROOT, rel)
            if not os.path.isfile(path):
                problems.append(f"baris {number}: berkas tidak ada: {rel}")
                continue
            m = regex.search(read(path))
            if not m:
                problems.append(
                    f"{rel}: pola tidak ditemukan lagi: {pattern}\n    Alasan aturan ini: {why}\n"
                    f"    Bila kodenya sengaja diubah bentuknya, perbarui aturan di perf/contract.txt."
                )
            elif m.group(1) != expected:
                problems.append(
                    f"{rel}: nilai berubah: {m.group(1)!r}, seharusnya {expected!r}\n    Alasan aturan ini: {why}"
                )
        elif kind == "terlarang":
            for path in source_files(rel):
                if os.path.isfile(path) and regex.search(read(path)):
                    short = os.path.relpath(path, ROOT)
                    problems.append(f"{short}: memuat sesuatu yang dilarang: {pattern}\n    Alasan: {why}")
        else:
            problems.append(f"baris {number}: jenis tidak dikenal: {kind}")

    if problems:
        print("=" * 70)
        print("PENJAGA PERFORMA: pengaturan performa berbeda dari perf/contract.txt")
        print("=" * 70)
        for p in problems:
            print("-", p)
        print()
        print("Bila perubahan ini TIDAK disengaja, kembalikan nilainya.")
        print("Bila SENGAJA, ubah aturannya di perf/contract.txt pada patch yang sama dan jelaskan alasannya")
        print("di catatan changelog, supaya penurunan performa tidak terjadi diam-diam.")
        return 1
    print(f"perf-guard: {checked} aturan performa cocok dengan perf/contract.txt.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
