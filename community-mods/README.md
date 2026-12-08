# Mod komunitas

Taruh berkas `.hnmod` di folder ini (unggah lewat GitHub). Build berikutnya mengompilasinya ke dalam mesin Rust. Di HP,
modnya muncul di layar Mod dalam keadaan mati; mengimpor berkas `.hnmod` yang sama (Impor di layar Mod) langsung menyalakannya. Versi yang jalan adalah versi yang ada di dalam mesin, bukan isi berkas yang diimpor.

- Hanya `.hnmod` (bundel mixin). `.hmod` yang berisi kode sumber butuh API mod yang belum ada di mesin ini.
- Kode mod berjalan di dalam game seperti bagian mesin. Masukkan hanya mod yang kamu percaya dan boleh kamu bagikan.
- Mod yang gagal dikompilasi dibuang; alasannya ada di `mod-log.txt` pada Release mesin.

| Berkas | Mod | Lisensi |
|---|---|---|
| `amber_lyrics-0.5.0.hnmod` | Amber Lyrics (lirik lagu di layar game, buatan Amber; lihat `docs/amber-lyrics.md`) | milik proyek ini |
| `amber_minimap-0.2.0.hnmod` | Amber Minimap (minimap dengan radar pemain dan mob, waypoint, titik kematian, zoom, mode gua, grid chunk; pengganti minimap yang dihapus dari mesin; lihat `docs/amber-minimap.md`) | MIT; cara mewarnai peta diadaptasi dari minimap Horizon, berkas LICENSE di dalam bundel |
| `litematica-2.1.1.hnmod` | Litematica (port Horizon dari Horizonmatica) | MIT, berkas LICENSE dan NOTICE di dalam bundel |
| `voice_chat-1.0.0.hnmod` | Voice Chat | MIT menurut `engine/Cargo.toml`; bundelnya tidak membawa berkas lisensi |

Voice Chat memakai mikrofon: izinnya ditanyakan Android saat modnya dinyalakan di layar Mod. Amber Lyrics mendeteksi lagu lewat siaran pemutar musik, tanpa izin apa pun (Spotify perlu Device Broadcast Status; lihat `docs/amber-lyrics.md`).
