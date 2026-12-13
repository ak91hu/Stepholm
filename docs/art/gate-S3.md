# Fotoreál kapu – S3 (Diszpécserközpont)

Generálta: `tools/art/gate/gate_s2s4.py` (spec 9.2), a `tools/art/build_all.py` kombinált S2–S4-renderjéből. Mérés: `gate/metrics.py`, 1600 × 900-as 16:9 nézet, égbolt = a render alfa-maszkja. Küszöbök: levágás < 0,5 %, fekete < 10 %, mikrorészlet p10 ≥ 15 és medián ≥ 50 a referencia-fényű 2–3. állapotban és a diorámán (1., 4., 5.: tájékoztató).

## Diszpécserközpont

| Plate | Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |
|---|---|---|---|---|---|---|---|---|---|
| `dispatch_w1` | 1 Hajnal | 32 / 0 | 22.0 | 210.1 | 0.063 | 4.233 | tájékoztató (teljesül) | OK | PASS |
| `dispatch_w2` | 2 Reggel | 32 / 0 | 56.8 | 482.4 | 0.032 | 4.520 | OK | OK | PASS |
| `dispatch_w3` | 3 Nappali üzem | 32 / 0 | 45.5 | 516.9 | 0.010 | 2.376 | OK | OK | PASS |
| `dispatch_w4` | 4 Esti műszak | 32 / 0 | 25.5 | 275.3 | 0.115 | 4.087 | tájékoztató (teljesül) | OK | PASS |
| `dispatch_w5` | 5 Éjszakai teljes üzem | 32 / 0 | 48.1 | 542.1 | 0.104 | 1.606 | tájékoztató (teljesül) | OK | PASS |

| Ellenőrzés | Eredmény |
|---|---|
| Horgonyok: slot-, csomópont- és edénypontok a 16:9 akció-biztos nézetben; dioráma-címkék a 20:9 és 4:3 kivágásban | 375 pont, 0 eltérés – PASS |
| Sprite-ok: megvannak, előszorzott alfa (RGB ≤ A, A = 0 alatt nincs szín), additív = átlátszatlan | 225 / 225, 0 eltérés – PASS |
| `gate/lint_s2s4.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség; a sprite-objektumokkal) | 5 jelenet, 0 eltérés – PASS |

Renderidők (i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):

| Tétel | Idő (s) |
|---|---|
| plate `dispatch_w1` | 1343.8 |
| plate `dispatch_w2` | 1449.9 |
| plate `dispatch_w3` | 1494.1 |
| plate `dispatch_w4` | 1490.8 |
| plate `dispatch_w5` | 1746.3 |
| 225 sprite összesen (átlag 14.3 s) | 3214.8 |

## Közös ellenőrzések

| Ellenőrzés | Eredmény |
|---|---|
| `assets/manifest.json`: minden fájl útja, mérete, SHA-256, szkript-hash, seed | 3303 tétel, hiányzó: 0, eltérő: 0 – PASS |
| Determinizmus: `build_all.py -- --only rail_menu,rail_sort,map,dispatch,warehouse,post --worlds 3 --w 640 --h 288 --samples 8 --sprite-samples 8 --limit 2 --tiles 2 --phase plates,sprites,manifest --no-gates` kétszer, 8 fixed render threads, seed 0 | 74 fájl, bájtra azonos – PASS |
| Determinizmus hatóköre | reduced run: world 3 (map: the diorama), 640 x 288 plate in 2 strips, 8 samples, plate set + anchors + the first 2 sprites of every sector + manifest; the full-resolution build is not run twice (render time) |

**Kapu: PASS**
