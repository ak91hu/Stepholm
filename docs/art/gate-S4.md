# Fotoreál kapu – S4 (Raktárváros, Postahivatal)

Generálta: `tools/art/gate/gate_s2s4.py` (spec 9.2), a `tools/art/build_all.py` kombinált S2–S4-renderjéből. Mérés: `gate/metrics.py`, 1600 × 900-as 16:9 nézet, égbolt = a render alfa-maszkja. Küszöbök: levágás < 0,5 %, fekete < 10 %, mikrorészlet p10 ≥ 15 és medián ≥ 50 a referencia-fényű 2–3. állapotban és a diorámán (1., 4., 5.: tájékoztató).

Az „előhívva” jelölésű képek a `tools/art/develop.py` árnyékgörbéjével készültek a render PNG-mesteréből (0033-as döntés); a sorok a görbe utáni mérések (`gate/metrics.py`).

## Raktárváros

| Plate | Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |
|---|---|---|---|---|---|---|---|---|---|
| `warehouse_w1` | 1 Hajnal | 32 / 0 | 23.2 | 75.7 | 0.000 | 5.101 | tájékoztató (teljesül) | OK | PASS |
| `warehouse_w2` | 2 Reggel | 32 / 0 | 127.7 | 243.8 | 0.001 | 0.881 | OK | OK | PASS |
| `warehouse_w3` | 3 Nappali üzem | 32 / 0 | 207.0 | 367.0 | 0.155 | 1.615 | OK | OK | PASS |
| `warehouse_w4` (előhívva) | 4 Esti műszak | 32 / 0 | 113.1 | 164.1 | 0.152 | 4.495 | tájékoztató (teljesül) | OK | PASS |
| `warehouse_w5` | 5 Éjszakai teljes üzem | 32 / 0 | 132.9 | 315.9 | 0.151 | 8.136 | tájékoztató (teljesül) | OK | PASS |

| Ellenőrzés | Eredmény |
|---|---|
| Horgonyok: slot-, csomópont- és edénypontok a 16:9 akció-biztos nézetben; dioráma-címkék a 20:9 és 4:3 kivágásban | 390 pont, 0 eltérés – PASS |
| Sprite-ok: megvannak, előszorzott alfa (RGB ≤ A, A = 0 alatt nincs szín), additív = átlátszatlan | 65 / 65, 0 eltérés – PASS |
| `gate/lint_s2s4.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség; a sprite-objektumokkal) | 5 jelenet, 0 eltérés – PASS |

Renderidők (i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):

| Tétel | Idő (s) |
|---|---|
| plate `warehouse_w1` | 2520.2 |
| plate `warehouse_w2` | 151.3 |
| plate `warehouse_w3` | 4802.6 |
| plate `warehouse_w4` | 3100.0 |
| plate `warehouse_w5` | 2383.0 |
| 65 sprite összesen (átlag 23.3 s) | 1515.8 |

## Postahivatal

| Plate | Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |
|---|---|---|---|---|---|---|---|---|---|
| `post_w1` (előhívva) | 1 Hajnal | 32 / 0 | 45.2 | 142.0 | 0.000 | 2.947 | tájékoztató (teljesül) | OK | PASS |
| `post_w2` | 2 Reggel | 32 / 0 | 19.1 | 63.9 | 0.000 | 8.995 | OK | OK | PASS |
| `post_w3` | 3 Nappali üzem | 32 / 0 | 52.8 | 186.5 | 0.000 | 8.277 | OK | OK | PASS |
| `post_w4` (előhívva) | 4 Esti műszak | 32 / 0 | 39.0 | 113.6 | 0.000 | 4.062 | tájékoztató (teljesül) | OK | PASS |
| `post_w5` | 5 Éjszakai teljes üzem | 32 / 0 | 58.9 | 210.4 | 0.000 | 7.473 | tájékoztató (teljesül) | OK | PASS |

| Ellenőrzés | Eredmény |
|---|---|
| Horgonyok: slot-, csomópont- és edénypontok a 16:9 akció-biztos nézetben; dioráma-címkék a 20:9 és 4:3 kivágásban | 260 pont, 0 eltérés – PASS |
| Sprite-ok: megvannak, előszorzott alfa (RGB ≤ A, A = 0 alatt nincs szín), additív = átlátszatlan | 395 / 395, 0 eltérés – PASS |
| `gate/lint_s2s4.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség; a sprite-objektumokkal) | 5 jelenet, 0 eltérés – PASS |

Renderidők (i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):

| Tétel | Idő (s) |
|---|---|
| plate `post_w1` | 1244.4 |
| plate `post_w2` | 1318.4 |
| plate `post_w3` | 1523.2 |
| plate `post_w4` | 2011.1 |
| plate `post_w5` | 1668.9 |
| 395 sprite összesen (átlag 12.0 s) | 4739.4 |

## Közös ellenőrzések

| Ellenőrzés | Eredmény |
|---|---|
| `assets/manifest.json`: minden fájl útja, mérete, SHA-256, szkript-hash, seed | 3303 tétel, hiányzó: 0, eltérő: 0 – PASS |
| Determinizmus: `build_all.py -- --only rail_menu,rail_sort,map,dispatch,warehouse,post --worlds 3 --w 640 --h 288 --samples 8 --sprite-samples 8 --limit 2 --tiles 2 --phase plates,sprites,manifest --no-gates` kétszer, 8 fixed render threads, seed 0 | 74 fájl, bájtra azonos – PASS |
| Determinizmus hatóköre | reduced run: world 3 (map: the diorama), 640 x 288 plate in 2 strips, 8 samples, plate set + anchors + the first 2 sprites of every sector + manifest; the full-resolution build is not run twice (render time) |

**Kapu: FAIL**
