# Fotoreál kapu – S2 (Rendezőpályaudvar – főmenü, Rendezőpályaudvar – mellékvágányok és edények, Szektortérkép (dioráma))

Generálta: `tools/art/gate/gate_s2s4.py` (spec 9.2), a `tools/art/build_all.py` kombinált S2–S4-renderjéből. Mérés: `gate/metrics.py`, 1600 × 900-as 16:9 nézet, égbolt = a render alfa-maszkja. Küszöbök: levágás < 0,5 %, fekete < 10 %, mikrorészlet p10 ≥ 15 és medián ≥ 50 a referencia-fényű 2–3. állapotban és a diorámán (1., 4., 5.: tájékoztató).

## Rendezőpályaudvar – főmenü

| Plate | Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |
|---|---|---|---|---|---|---|---|---|---|
| `rail_menu_w1` | 1 Hajnal | 32 / 16 | 6.6 | 27.2 | 0.000 | 0.011 | tájékoztató (alatta) | OK | PASS |
| `rail_menu_w2` | 2 Reggel | 32 / 15 | 84.2 | 202.1 | 0.000 | 0.173 | OK | OK | PASS |
| `rail_menu_w3` | 3 Nappali üzem | 32 / 14 | 202.3 | 332.3 | 0.000 | 0.140 | OK | OK | PASS |
| `rail_menu_w4` | 4 Esti műszak | 32 / 14 | 121.6 | 364.5 | 0.153 | 1.782 | tájékoztató (teljesül) | OK | PASS |
| `rail_menu_w5` | 5 Éjszakai teljes üzem | 32 / 14 | 72.9 | 319.0 | 0.157 | 0.182 | tájékoztató (teljesül) | OK | PASS |

| Ellenőrzés | Eredmény |
|---|---|
| Horgonyok: slot-, csomópont- és edénypontok a 16:9 akció-biztos nézetben; dioráma-címkék a 20:9 és 4:3 kivágásban | 0 pont, 0 eltérés – PASS |
| `gate/lint_s2s4.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség; a sprite-objektumokkal) | 5 jelenet, 0 eltérés – PASS |

Renderidők (i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):

| Tétel | Idő (s) |
|---|---|
| plate `rail_menu_w1` | 66.6 |
| plate `rail_menu_w2` | 1964.5 |
| plate `rail_menu_w3` | 1908.3 |
| plate `rail_menu_w4` | 2205.2 |
| plate `rail_menu_w5` | 2305.3 |

## Rendezőpályaudvar – mellékvágányok és edények

| Plate | Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |
|---|---|---|---|---|---|---|---|---|---|
| `rail_sort_w1` | 1 Hajnal | 32 / 5 | 6.6 | 8.8 | 0.000 | 0.012 | tájékoztató (alatta) | OK | PASS |
| `rail_sort_w2` | 2 Reggel | 32 / 5 | 72.5 | 118.4 | 0.000 | 0.003 | OK | OK | PASS |
| `rail_sort_w3` | 3 Nappali üzem | 32 / 5 | 206.9 | 297.1 | 0.000 | 0.116 | OK | OK | PASS |
| `rail_sort_w4` | 4 Esti műszak | 32 / 5 | 91.6 | 155.3 | 0.015 | 1.129 | tájékoztató (teljesül) | OK | PASS |
| `rail_sort_w5` | 5 Éjszakai teljes üzem | 32 / 5 | 153.8 | 477.8 | 0.031 | 0.000 | tájékoztató (teljesül) | OK | PASS |

| Ellenőrzés | Eredmény |
|---|---|
| Horgonyok: slot-, csomópont- és edénypontok a 16:9 akció-biztos nézetben; dioráma-címkék a 20:9 és 4:3 kivágásban | 390 pont, 0 eltérés – PASS |
| Sprite-ok: megvannak, előszorzott alfa (RGB ≤ A, A = 0 alatt nincs szín), additív = átlátszatlan | 520 / 520, 0 eltérés – PASS |
| `gate/lint_s2s4.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség; a sprite-objektumokkal) | 5 jelenet, 0 eltérés – PASS |

Renderidők (i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):

| Tétel | Idő (s) |
|---|---|
| plate `rail_sort_w1` | 7801.2 |
| plate `rail_sort_w2` | 1834.0 |
| plate `rail_sort_w3` | 61.1 |
| plate `rail_sort_w4` | 2338.8 |
| plate `rail_sort_w5` | 2532.4 |
| 520 sprite összesen (átlag 43.9 s) | 22805.2 |

## Szektortérkép (dioráma)

| Plate | Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |
|---|---|---|---|---|---|---|---|---|---|
| `diorama` | 0 Dioráma | 32 / 0 | 114.9 | 404.4 | 0.248 | 0.000 | OK | OK | PASS |

| Ellenőrzés | Eredmény |
|---|---|
| Horgonyok: slot-, csomópont- és edénypontok a 16:9 akció-biztos nézetben; dioráma-címkék a 20:9 és 4:3 kivágásban | 18 pont, 0 eltérés – PASS |
| Sprite-ok: megvannak, előszorzott alfa (RGB ≤ A, A = 0 alatt nincs szín), additív = átlátszatlan | 8 / 8, 0 eltérés – PASS |
| `gate/lint_s2s4.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség; a sprite-objektumokkal) | 1 jelenet, 0 eltérés – PASS |

Renderidők (i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):

| Tétel | Idő (s) |
|---|---|
| plate `diorama` | 1064.7 |
| 8 sprite összesen (átlag 90.8 s) | 726.7 |

## Közös ellenőrzések

| Ellenőrzés | Eredmény |
|---|---|
| `assets/manifest.json`: minden fájl útja, mérete, SHA-256, szkript-hash, seed | 3303 tétel, hiányzó: 0, eltérő: 0 – PASS |
| Determinizmus: `build_all.py -- --only rail_menu,rail_sort,map,dispatch,warehouse,post --worlds 3 --w 640 --h 288 --samples 8 --sprite-samples 8 --limit 2 --tiles 2 --phase plates,sprites,manifest --no-gates` kétszer, 8 fixed render threads, seed 0 | 74 fájl, bájtra azonos – PASS |
| Determinizmus hatóköre | reduced run: world 3 (map: the diorama), 640 x 288 plate in 2 strips, 8 samples, plate set + anchors + the first 2 sprites of every sector + manifest; the full-resolution build is not run twice (render time) |

**Kapu: PASS**

# Játékba építés (S2-29)

## Beépített plate-ek (S2-29)

| Plate | Állapotok | Használat | Eredmény |
|---|---|---|---|
| `plates/rail/rail_menu_w{1–5}_{high,mid,low}.jpg` (+ `_blur`, `_alpha`, `.anchors.json`) | 1–5 | Főmenü-háttér, 30 s-os fényváltás (`MenuLightState`) | PASS |
| `plates/map/diorama_{high,mid,low}.jpg` (+ `_blur`, `_alpha`, `.anchors.json`) | 0 | Szektortérkép-háttér | PASS |
| `sprites/map/dome_s{2–9}.png` (+ `.json` sidecar, premultiplied) | 0 | Üvegbúrák zárolt szektorokon, 0,8 s emelkedéssel | PASS |

## Játékoldali ellenőrzések

| Ellenőrzés | Eredmény |
|---|---|
| Horgonyok: 9 `design_label` a 4:3 (`[200,1400]`) és 20:9 (`[−200,1800]`) kivágásban (`MenuDioramaTest.labelChipsStayInsideBothCrops`, 3 képaránnyal) | PASS |
| Búrák: csak a 2–9. szektoron, érvényes téglalapok a tervezési nézeten belül (`domesCoverLockedSectorsOnly`) | PASS |
| Búra-emelkedés 0,8 s, végén `sector_unlock` (`domeRiseLastsPointEightSeconds`) | PASS |
| `menu` probe: kontraszt 8/8, stretch 1/1 | PASS |
| `sector-map` probe: kontraszt 23/23, stretch 3/3 | PASS |
| `settings` probe (5. sor: `Mozgás: teljes/kevesebb`): kontraszt 9/9, stretch 2/2 | PASS |
| Menü fényváltás: 5 állapot pingpong, 1,6 s simított áttűnés, csökkentett mozgásnál statikus (`MenuLightStateTest` jellegű 3 teszt a `MenuDioramaTest`-ben) | PASS |
| Zene: menü és szektortérkép `startMenu` Szabad profillal, belépéskor `startSector` (S2-23 `MusicWiring`, új kód nélkül) | PASS |

A `rail_sort_*`, `rail_menu` slot-sprite-ok és a további szektor-plate-ek (S2-25–S2-27) a render-folyamat
lezárásakor, saját bejegyzéssel kerülnek be; a játék a variáns-plate-ekre a `rail_game_*`
fallbackot használja (0021 döntés), ezért a kapu rájuk nem blokkol.

**Játékba építés: PASS**
