# Fotoreál kapu – S1 (Rendezőpályaudvar)

Generálta: `tools/art/gate/rail_gate.py` (spec 9.2). Mérés: `gate/metrics.py`, 1600 × 900-as 16:9 nézet, égbolt = a render alfa-maszkja (a köd- és felhőréteg az égbolthoz tartozik). Küszöbök: levágás < 0,5 %, fekete < 10 %, mikrorészlet p10 ≥ 15 és medián ≥ 50 a referencia-fényű 2–3. állapotban (1., 4., 5.: tájékoztató).

| Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |
|---|---|---|---|---|---|---|---|---|
| 1 Hajnal | 32 / 5 | 5.2 | 7.1 | 0.000 | 0.025 | tájékoztató (alatta) | OK | PASS |
| 2 Reggel | 32 / 5 | 59.4 | 87.0 | 0.000 | 0.002 | OK | OK | PASS |
| 3 Nappali üzem | 32 / 5 | 168.3 | 226.8 | 0.000 | 0.116 | OK | OK | PASS |
| 4 Esti műszak | 32 / 5 | 49.6 | 151.6 | 0.218 | 1.916 | tájékoztató (teljesül) | OK | PASS |
| 5 Éjszakai teljes üzem | 32 / 5 | 108.7 | 245.6 | 0.334 | 0.001 | tájékoztató (teljesül) | OK | PASS |

Forrás: render PNG.

| Ellenőrzés | Eredmény |
|---|---|
| `gate/lint_all.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség) | 22 jelenet, 0 eltérés – PASS |
| `assets/manifest.json`: minden fájl útja, mérete, SHA-256, szkript-hash, seed | 664 tétel, hiányzó: 0, eltérő: 0 – PASS |
| Determinizmus: `build_rail.py -- --only all --worlds 3 --w 640 --h 288 --samples 8 --sprite-samples 8 --limit 4` kétszer, 8 fixed render threads, seed 0 | 18 fájl, bájtra azonos – PASS |
| Determinizmus hatóköre | csökkentett futás: csak a 3. állapot, 640 × 288-as plate, 8 minta, a plate-készlet + az első 4 slot-sprite + manifest; a teljes felbontású, 5 állapotú buildet nem futtatjuk kétszer (renderidő) |
| Betűtípusok (Anton, Inter) | `tools/art/fonts/` – megvannak, a beépített font nem kellett |

Renderidők (Intel i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):

| Tétel | Idő (s) |
|---|---|
| plate, 1. állapot | 6203.8 |
| plate, 2. állapot | 1629.5 |
| plate, 3. állapot | 1734.4 |
| plate, 4. állapot | 2040.4 |
| plate, 5. állapot | 2091.7 |
| sprite-k (48 slot + 8 kulcs + daru), 1. állapot | 2349.9 |
| sprite-k (48 slot + 8 kulcs + daru), 2. állapot | 3964.4 |
| sprite-k (48 slot + 8 kulcs + daru), 3. állapot | 3813.3 |
| sprite-k (48 slot + 8 kulcs + daru), 4. állapot | 2478.5 |
| sprite-k (48 slot + 8 kulcs + daru), 5. állapot | 2541.8 |

**Kapu: PASS**
