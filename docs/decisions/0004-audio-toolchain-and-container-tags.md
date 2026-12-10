# 0004 – Hang-eszközlánc: Python 3.13 a 3.11 helyett; a konténer kötelező fejlécmezői

Dátum: 2026-12-10 · Story: S1-18 · Állapot: elfogadva

## 1. Python-verzió
### Ellentmondás
- CLAUDE.md és S1-18: `tools/audio` Python 3.11 + numpy/scipy.
- A hangkészlet a `.venv-audio` környezetben (Python 3.13.14, numpy 2.5.3, scipy 1.18.1,
  `tools/audio/requirements.txt`) készül; a `provenance.json` `libs.python` mezője ezt rögzíti.

### Döntés
- A rögzített numpy 2.5.3 és scipy 1.18.1 `Requires-Python: >=3.12` (a csomagok METADATA-ja), így Python 3.11-en nem
  telepíthető; a 3.11-es környezet régebbi
  numpy/scipy-t kényszerítene, ami a szintézis (szűrők, FFT, véletlen-generátor) bitpontos kimenetét és így a
  `sha256_pcm16` értékeket megváltoztatná.
- A determinizmus a teljes verziókészlethez kötött (Python + numpy + scipy + ffmpeg), és ezt minden tétel
  eredetnyilvántartása tartalmazza; a determinizmus-ellenőrzés (két build, azonos `sha256_pcm16`) ugyanebben a
  környezetben fut. A forrás nem használ 3.11 utáni nyelvi elemet.
- Verzióváltás (Python vagy numpy/scipy) csak új döntési bejegyzéssel és a teljes hangkészlet újragenerálásával.

## 2. Metaadat a kiadási fájlokban
### Követelmény
- S1-18 és spec 8A: a kiadási fájlok metaadat nélkül; a `forbiddenTerms` kapu ezeket is vizsgálja.

### Döntés
- OGG (Android): a kódolás után kódolás nélküli újracsomagolás (`-c copy -map_metadata -1 -map_metadata:s:a:0 -1
  -fflags +bitexact`); a Vorbis-megjegyzésblokk üres (nincs `encoder=` címke). Megmarad a Vorbis-szabvány által
  kötelező vendor-mező, bitpontos módban verzió nélküli `ffmpeg` értékkel.
- MP3 (web): ID3 nincs (`-id3v2_version 0`, `-map_metadata -1`). Elfogadott kivétel: a Xing/Info keret LAME-fejléce
  marad, mert ez hordozza a kódoló-késleltetést és a kitöltést (gapless lejátszás, a hurok `loopStart/loopEnd`
  értékei és a `calib_impulse.mp3` kalibráció, spec 8A.6). A dekóderek (pl. az ffmpeg/Chromium mp3-dekóder) csak
  `LAME`/`Lavf`/`Lavc` kezdetű kódoló-azonosítónál olvassák a késleltetés-mezőt, és a fejléc CRC-je erre a 9 bájtra
  is kiterjed, ezért a bitpontos módban írt, verzió nélküli `Lavf lame` azonosító nem törölhető.
- Egyik mező sem tartalmaz személyes adatot, útvonalat, dátumot vagy tiltott kifejezést.
