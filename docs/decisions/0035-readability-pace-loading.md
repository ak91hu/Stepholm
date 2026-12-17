# 0035 – Betűk, tempó, magyarázatok, világosabb háttér, gyorsabb webes indulás

Dátum: 2026-12-17 · Állapot: elfogadva · Kérte: a játék tulajdonosa (játékteszt után)

## Visszajelzés
1. A betűtípus legyen egyedibb, illjen a játék hangulatához.
2. A böngészőben rettentő lassan indul a játék.
3. A lejátszás túl gyors, nem látszik, mi történik.
4. Legyen követhető az algoritmus futása, és legyen lehetőség magyarázó szövegek bekapcsolására.
5. A háttér túl sötét: legyen világosabb, jobban látható, de ne égjen ki.

## Döntések

### Betűk (felülírja a 0002 betűválasztását; az elv – előre generált BMFont, `tools/fonts/BuildFonts.java` – marad)
| Fájl | Betű | Használat |
|---|---|---|
| `barlow-20`, `barlow-26` | Barlow Regular / Medium | felirat, törzsszöveg |
| `barlowc-34`, `barlowc-52` | Barlow Condensed SemiBold / Bold | címsor, nagy cím |
| `stencil-96` | Saira Stencil One | márka („Stepholm”), nagy számok |
| `mono-22` | Space Mono | pszeudokód, változók |

Indoklás: a Barlow a vasúti és közúti táblák betűiből indul, a Saira Stencil a konténerek sablonfeliratait idézi,
a Space Mono a régi irodagépek írását – a rendezőpályaudvar, raktár és posta jelenetekhez illenek. Mind SIL OFL 1.1,
fenntartott betűnév nélkül (a bitmapes átalakítás így nem ütközik a névhasználati kikötéssel). A hiányzó jeleket
(✕, ▹, ⟨ ⟩ …) sorban az Inter, majd a DejaVu Sans Mono adja. A Barlow szűk szóközét a generátor a betűméret 26%-ára
szélesíti. A 18 magyar ékezetes betűt a `FontCoverageTest` ellenőrzi.

### Tempó (eltérés a spec 9.5 / S05 értékeitől)
A spec 280 ms-os lépésanimációt (`motion.step.ms`) és 0,6 s-os narrációs szünetet ír elő. A játékteszt szerint ez 1×-en
követhetetlen, ezért: lépésanimáció 650 ms, szünet 1,5 s (1×-en ≈ 2,2 s lépésenként); bekapcsolt magyarázatnál a szünet
3 s. A gyorsítás (2×, 4×) és a lassítás (0,5×, 0,25×) megmarad.

### Magyarázatok
Beállítás (`Magyarázatok: be/ki`), pályán az E billentyű vagy a narrációs panel kapcsolója. Bekapcsolva a narráció alatt
megjelenik az éppen végrehajtott pszeudokód-sor magyarázata: miért van ott a sor (`explain.<eljárás>.<sor>`, minden
sorhoz mindkét nyelven, önállóan megírva). A `CodeTrackTest` minden pálya minden eljárásának minden sorára megköveteli a
kulcsot. Alapértelmezés: ki (a felület nem változik annak, aki nem kéri).

### Világosabb háttér
A plate-ek fénye fényállapotonként nagyon eltér: a probe-képek a legvilágosabb (3.) állapotot mutatják (a rendezőpályaudvar
mediánja 0,30), egy új játékos viszont az 1.-et látja (0,10; a diszpécserközpontban 0,07). Ezért nem egységes emelés,
hanem plate-enként mért tónusgörbe (`PlateLight`): betöltéskor a plate medián világosságából γ = ln(medián) / ln(0,36),
1,0 és 2,2 közé szorítva, és a jelenet c^(1/γ) görbével rajzolódik. A 0,6 fölötti tónusok simán visszatérnek az eredeti
értékhez (váll), így a fekete 0, a fehér 1 marad, semmi nem vágódik ki és semmi nem sötétedik. A görbe a teljes
világrétegre (plate és a vele együtt renderelt tárgyak) érvényes, így a konténerek a háttérrel egy fényben maradnak.
A célnál világosabb plate (pl. a menü nappali égboltja) változatlan.
Javítás közben: a menü fényállapot-áttűnése a második plate-et nem szorozta az áttetszőséggel (premultiplikált keverés),
ezért a két kép összeadódott – innen jött a menü égboltjának 12%-os kiégése. Most valódi áttűnés, 0% kiégéssel.
Mérés (1600×900 probe, a jelenet sávja): 3. állapot medián 60 → 76, 1. állapot 56 → 82; kiégett pixel 0%.
A sáv-sötétítés 0,55-ről 0,45-re csökkent; a másodlagos szövegszín #B9B3A7-ről #C6C0B4-re világosodott, hogy a
világosabb háttéren is ≥ 4,5 : 1 maradjon a kontraszt. A probe-ok `@wN` utótaggal más fényállapotban is futtathatók
(pl. `--probe=level-watch@w1`).

### Gyorsabb webes indulás
Korábban az előtöltő minden képet letöltött az első képkocka előtt (≈ 89 MB sprite, 15 MB UI-készlet, a plate-ek, 9 MB-os
tömörítetlen JS). Most:
- az első képkockához csak a menü, a térkép és a beállítások fájljai kellenek (≈ 8,4 MB, ebből a JS gzip-pel ≈ 1 MB);
- a UI-készletből csak a képernyőhöz illő sűrűségű atlasz töltődik (a laza renderek futás közben nem kellenek);
- a jelenetek plate-jei és sprite-jai (`WebAssetStream`) a háttérben jönnek, szektorsorrendben; ha a játékos olyan pályát
  nyit, amelynek fájljai még nem értek ide, egy töltőképernyő előre veszi és megvárja őket (`AssetStream`). Egy jelenet
  egyszerre egy fényállapotot mutat, ezért csak annak a fájljaira vár, és minden szektor aktuális fényállapota jön
  először. Mérés helyben, 3 MB/s-ra fojtott hálózaton: az első pálya a térképről ≈ 2 s alatt nyílik meg;
- a JS-build minifikált (`obfuscated = true`): 9,1 MB → 3,1 MB.
Asztali és Android változaton minden fájl helyben van (`AssetStream.LOCAL`), ott nincs változás.
