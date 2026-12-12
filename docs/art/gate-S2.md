# Játékba építési kapu – S2 (Rendezőpályaudvar bővítés)

Ez a bejegyzés a render-oldali kapu (`tools/art/gate/`, S2-25–S2-27, külön folyamatban fut)
játékoldali párja: mely új plate-ek kerültek be az S2 képernyőibe (S2-29), és mit ellenőrzött
a játék rajtuk. A render-metrikákat (anyag/fény/kamera lint, determinizmus) a render-folyamat
rögzíti; az alábbi tételek a játékba építés feltételei.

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
