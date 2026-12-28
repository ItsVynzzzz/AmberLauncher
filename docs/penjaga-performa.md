# Penjaga performa

Tujuannya satu: **sebuah patch tidak boleh menurunkan performa game tanpa ketahuan.**

## Cara kerja

- `perf/contract.txt` mencatat nilai-nilai yang terbukti memengaruhi FPS atau jeda di HP: flag JVM (GC, JIT, metaspace),
  pengaturan bawaan launcher (resolusi, mode optimasi, RAM), konfigurasi renderer MobileGlues, dan jarak pandang awal.
  Tiap aturan menyebut alasannya, biasanya dengan rujukan ke log HP yang membuktikannya.
- `scripts/perf-guard.py` membaca kode sumber dan membandingkannya dengan kontrak. Gradle menjalankannya sebelum setiap
  build (tugas `verifyPerfContract`). Bila ada yang berbeda, **build gagal** dengan pesan yang menyebut berkas, nilai
  lama, nilai baru, dan alasan aturannya.

## Bila perubahannya memang disengaja

Ubah barisnya di `perf/contract.txt` **pada patch yang sama** dan tulis alasannya di catatan changelog patch itu.
Dengan begitu setiap perubahan performa meninggalkan jejak di riwayat repo, dan tidak ada yang berubah diam-diam.

## Membandingkan dua log dari versi berbeda

Setiap sesi game mencatat dua hal di log:

- `[Konfigurasi] sidik=xxxxxxxx`: sidik dari flag JVM, heap, renderer, skala resolusi, dan mode optimasi yang benar-benar
  dipakai. Tidak memuat versi launcher. **Sidik sama berarti pengaturan performa persis sama**, jadi bila FPS-nya beda,
  penyebabnya bukan pengaturan itu (melainkan HP yang panas, memori Android yang menipis, mod, server, atau dunianya).
- Baris `[Kinerja]` tiap 30 detik memuat `FPS: rata-rata ..., terendah ...` selain beban CPU thread render, jeda GC beserta
  penyebabnya, RAM, dan suhu HP.

## Yang tidak bisa dijaga oleh kontrak

Suhu HP, tekanan memori Android, mod, server, dan dunia yang dimainkan. Untuk itu pakai baris `[Kinerja]` di log.
