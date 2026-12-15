# Stepholm

**Játék a böngészőben / Play in the browser: https://ak91hu.github.io/Stepholm/**

Lépésről lépésre bejárható város az algoritmusokhoz: végtelen, adaptív oktatójáték az algoritmusok és adatszerkezetek tananyagához (47 téma), fotorealisztikus,
előre renderelt világban, saját szintézisű hanggal, magyar és angol felülettel. Minden lépés egy determinisztikus
algoritmus-trace visszajátszása: a képernyő soha nem futtat algoritmust, a játékos döntéseit a `StepJudge`
ítéli meg a referencia-trace-hez képest.

Sprint 1 („Járható váz”): a beszúró rendezés (T03) a Rendezőpályaudvaron **Megfigyelés** és **Jóslás** módban
játszható; főmenü, szektortérkép, beállítások, nyelvváltás (HU · EN) újraindítás nélkül.

Sprint 2 („Rendezőpályaudvar”): T01–T09 = COMPLETE. Új a **Végrehajtás** mód (a játékos maga rakja le
a lépéseket; T03–T09), a **Növekedési verseny** Labor (grafikon, sorrend, kártya-állítások),
a végtelen **Gyakorlópálya** (adaptív feladatok a témákból) és a **Feladatműhely** (P01 Vágányfoglalás:
Megértés → Terv → Saját kód letöltéssel → Visszatekintés). A főmenü és a szektortérkép saját
rendereket kapott (fényváltás, dioráma üvegbúrákkal).

Sprint 3 („Diszpécserközpont”): T10–T12 = COMPLETE. Új a **Kihívás** mód (súlyozott
műveleti költség, keretgazdálkodás, néma végrehajtás, végső összesítés), a
**Diszpécser-nézet** (hívásfa + rangsor) és a P08 Fénypanel Feladatműhely-feladat;
az **Ismétlés-ütemező** a Napi gyakorlás adagját számolja.

Sprint 5 („Erdő”): T23–T30 = COMPLETE. Új a **Fa-nézet**
(rétegenkénti automatikus elrendezés, forgatás-animáció, RB-színezés, size/max
feliratok az augmentált csúcsokon) az Erdő szektorban (T23–T30, 24 új szint),
Végrehajtás módban irány-, FIXUP-eset- és forgatás-választással.
A Feladatműhely P10 Magszóródás és P11 Rakománypakolás feladatokkal bővült.

| Fa-nézet (balra-forgatás) | Fa-nézet (angol) |
|---|---|
| ![Fa-nézet](docs/visual/sprint-5/tree-view.png) | ![Fa-nézet angolul](docs/visual/sprint-5/tree-view_en.png) |

| Jobbra-forgatás | Végrehajtás mód (Erdő) |
|---|---|
| ![Jobbra-forgatás](docs/visual/sprint-5/rb-rotate.png) | ![Végrehajtás](docs/visual/sprint-5/tree-execute.png) |

Sprint 4 („Raktárváros és Postahivatal”): T13–T22 = COMPLETE. Új a **Mutató-nézet**
(csomópontok + nyilak + memóriatömb: verem, sor, láncolt lista, tömbös objektumtároló,
gyökeres fa) és a **Postahivatal-nézet** (rekeszek, láncok, kipróbálási sorozat:
közvetlen címzés, láncolás, hasítófüggvények, nyílt címzés, dupla hasítás);
a Raktárváros (T13–T17) és a Postahivatal (T18–T22) szektor 30 új szinttel,
tévhit-magyarázatokkal és kvízzel. A Feladatműhely P03 Levélútvonalak,
P05 Csomagszámok és P06 Rakodótér feladatokkal bővült.

Tanulás a pályákon túl: a **Ma** képernyő napi adagot állít össze (esedékes ismétlés, egy új lépcsőfok, Heti kihívás),
a **Végtelen műszak** vegyes feladatokat ad három biztonsági ponttal, a **Téma részletei** a tudásszintet, a kötelező
eseteket és a felejtési görbét mutatja, a **Kvíz** az elméletet kérdezi. A Jóslás és a Végrehajtás között a **Kiegészítés**
áll: a lépések fele készen van. A mentés kódként átvihető másik eszközre;
a webes változat az első teljes betöltés után internet nélkül is indul.

| Ma | Téma részletei |
|---|---|
| ![Ma](docs/visual/sprint-4/today.png) | ![Téma részletei](docs/visual/sprint-4/topic.png) |

| Végtelen műszak | Kvíz |
|---|---|
| ![Végtelen műszak](docs/visual/sprint-4/shift.png) | ![Kvíz](docs/visual/sprint-4/quiz.png) |

![Raktárváros: láncolt lista mutatókábelekkel](docs/visual/sprint-4/warehouse-scene.png)

![Postahivatal: láncolt hasító táblázat](docs/visual/sprint-4/post-scene.png)

![Mutató-nézet (Raktárváros)](docs/visual/sprint-4/list-view.png)

| Postahivatal-nézet | Postahivatal-nézet (angol) |
|---|---|
| ![Postahivatal-nézet](docs/visual/sprint-4/hash-view.png) | ![Postahivatal-nézet angolul](docs/visual/sprint-4/hash-view_en.png) |

![Kihívás mód](docs/visual/sprint-3/challenge.png)

| Diszpécser-nézet | Kihívás mód |
|---|---|
| ![Diszpécser-nézet](docs/visual/sprint-3/pq-view.png) | ![Kihívás](docs/visual/sprint-3/challenge.png) |

![Végrehajtás mód](docs/visual/sprint-2/level-execute.png)

| Főmenü (új render) | Szektortérkép (dioráma) | Feladatműhely |
|---|---|---|
| ![Főmenü](docs/visual/sprint-2/menu.png) | ![Szektortérkép](docs/visual/sprint-2/sector-map.png) | ![Műhely](docs/visual/sprint-2/workshop-plan.png) |

![Jóslás mód a Rendezőpályaudvaron](docs/visual/sprint-1/level-predict.png)

| Főmenü | Megfigyelés mód |
|---|---|
| ![Főmenü](docs/visual/sprint-1/menu.png) | ![Megfigyelés mód](docs/visual/sprint-1/level-watch.png) |

A Rendezőpályaudvar öt világa ugyanabból a Blender-jelenetből, Cycles-szel renderelve (3200 × 1440, a teljes
minőségű plate-ek; a konténerek külön, árnyékfogóval renderelt sprite-ok):

| 2. világ – reggel | 5. világ – esős éjszaka |
|---|---|
| ![2. világ](assets/plates/rail/rail_game_w2_high.jpg) | ![5. világ](assets/plates/rail/rail_game_w5_high.jpg) |

## Követelmények

- JDK 17 vagy újabb a Gradle futtatásához (a toolchain-t a Gradle maga tölti le; a kód nyelvi szintje 17).
- Hálózat az első buildhez (Maven Central, services.gradle.org).
- Asztali futtatáshoz OpenGL 3.2-képes grafikus kijelző.
- A `check` helyesírás-ellenőrzéséhez (`:core:spellcheck`): Python 3.11+ és a `spylls` csomag egy `.venv-i18n`
  környezetben (`python -m venv .venv-i18n`, majd `.venv-i18n/Scripts/python -m pip install spylls`, Unixon
  `.venv-i18n/bin/python`); a hu_HU és en_GB szótárakat az első futás tölti le a `tools/i18n/.dict-cache/` mappába.
- Csak az asset-pipeline-hoz: Blender 5.0.1 (bpy, Python 3.11), Python 3.11 + numpy/scipy, ffmpeg.
- Webes és Android buildhez: lásd `web/` és `android/` (gdx-teavm 1.6.2, AGP 9.5.1, Android SDK).

## Futtatás

```
./gradlew :lwjgl3:run                 # játék (asztali, fejlesztői indító)
./gradlew check                       # tesztek, ArchUnit, JaCoCo, tiltott kifejezések
./gradlew sprintGate -Psprint=5       # sprint-kapu
./gradlew :core:puzzleGate            # Feladatműhely-kapu: 10 000 seed minden feladatra
```

Windows alatt `gradlew.bat`. VisualProbe (képernyőkép n frame után, majd kilépés 0 kóddal):

```
./gradlew :lwjgl3:run --args="--probe=level-predict --out=docs/visual/sprint-1/level-predict.png"
```

Kapcsolók: `--probe=<menu|sector-map|settings|level-watch|level-predict|level-feedback|level-correct|level-result|
level-execute|growth-race|growth-order|growth-claims|growth-t01|practice-yard|workshop-plan|heap-view|merge-view|
challenge|pq-view|list-view|hash-view|tree-view|tree-execute|rb-rotate|today|topic|quiz|shift|weekly|workshop|save-code|lens>`, továbbá `smoke` (minden pálya végigjátszása érintéssel),
`view.<pálya>.<lépés>[.alt]`, `predict.<pálya>.<kérdés>`, `execute.<pálya>.<lépés>`, `practice.<téma>`,
`--out=<png>` (a projektgyökérhez képest), `--frames=<n>` (alapértelmezés 30), `--lang=<hu|en>`, `--pseudo`
(pszeudo-lokalizáció), `--size=<szélesség>x<magasság>`. A `lens` kép a nagyított nézetet mutatja, a kontrasztmérése nem értelmezhető. A probe a képpel együtt `<png>.contrast.json`-t ír: minden szövegfutam kontrasztja a
valódi (szöveg nélkül renderelt) háttéren, a küszöb 4,5 : 1 (nagy szövegnél 3 : 1).

## Webes kiadás (GitHub Pages)

A böngészős változat a `./gradlew :web:webDist` kimenete (`web/build/dist/js/release/webapp/`), és GitHub Pagesen
fut: https://ak91hu.github.io/Stepholm/. A `.github/workflows/pages.yml` minden `main`-re érkező push után JDK 25-tel
lefordítja a webes buildet, és közzéteszi. Egyszeri beállítás a repóban: **Settings → Pages → Source: GitHub Actions**.

Helyi próba: `./gradlew :web:gdx_teavm_web_js_release_run` (helyi szerver, 8080-as port).
Két webes backend: Wasm GC (`web/build/dist/wasm`, ha a böngésző tudja) és JS-fallback (`web/build/dist/js`)
egyetlen `index.html`-lel; a zenét MP3-stemekből keveri a `WebAudioMusicEngine`.

## Vezérlés

| Hol | Billentyű | Hatás |
|---|---|---|
| Menük | ↑ / ↓, Enter, Esc | választás, indítás, vissza / kilépés |
| Beállítások | ← / → | hangerő |
| Szektortérkép | nyilak, Enter, Esc | szektor; a Rendezőpályaudvaron ↑/↓ szint, ←/→ mód; T: téma részletei, L: labor |
| Szint | Szóköz | lejátszás / szünet |
| | → / ← | következő / előző lépés (Jóslásban a megválaszolatlan döntési pont után zárolt) |
| | + / − | sebesség 0,25×–4× |
| | R, Esc | újrakezdés, vissza a térképre |
| Jóslás | 1–4 (vagy ↑/↓ + Enter, kattintás) | válasz |
| | H | tipp (háromszintű; a harmadik csillagba kerül) |
| | Enter | tovább a tévhit-kártya után a helyes lépéssel |

## Fejlesztői parancsok

```
./gradlew :core:generateSfx                                  # hangeffektek (assets/sfx/*.wav)
java tools/fonts/BuildFonts.java                             # BMFont-ok (assets/fonts), lásd docs/decisions/0002-font.md
java -cp "core/build/classes/java/main;core/build/resources/main" codeworld.curriculum.WriteCoverageReport docs/curriculum-coverage.md   # Unixon ':' elválasztó
./gradlew forbiddenTerms forbiddenBrands                     # tiltott kifejezések és márkanév
python tools/art/ui_kit.py -- --out build/ui/ui_kit@3x.png   # UI-anyagkészlet (Blender)
python3 tools/art/gate/ui_gate.py build/ui/ui_kit@3x.png assets/ui/kit
python3 tools/i18n/numerals.py --test                        # számnév-formák
```

A teljes lista: `CLAUDE.md`, „Hasznos parancsok”.

## Mappaszerkezet

```
core/        tiszta Java (nyelvi szint 17), libGDX nélkül: algo (algoritmusok + trace), game (szabályok, módok,
             pontozás), curriculum (T01–T47, lefedettség), content (szintek, narráció), learn (tudásszint,
             adaptív motor, hibás modellek), i18n (Msg, számnevek, HU/EN szövegek), audio, puzzle, gate
gdx/         libGDX megjelenítés: screen (főmenü, szektortérkép, beállítások), level (ArrayLevelScreen,
             TracePlayer, LayeredCompositor, SlotView, Hud), ui (Palette, tokenek, UI-kit, matt üveg, skin)
lwjgl3/      asztali indító és VisualProbe
web/         gdx-teavm indító és betöltő          android/  Android-modul (AAB)
assets/      generált assetek: plates/, sprites/, ui/, fonts/, sfx/, audio/, manifest.json
tools/       art (Blender-szkriptek, kapuk), audio, fonts, i18n, puzzles, ci
docs/        spec, döntések (decisions/), probe-képek (visual/sprint-N/), lefedettség, sprint-review-k
stories/     a sprintek story-jai          SPRINT_STATUS.md  a sprint állapota
```

## Licencek

Betűk: Inter és Anton (SIL Open Font License 1.1), DejaVu Sans Mono (Bitstream Vera / DejaVu licenc) –
a szövegek az `assets/fonts/` alatt. Minden kép és hang a repó saját pipeline-jából, seedből készül.
