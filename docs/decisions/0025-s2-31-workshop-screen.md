# 0025 – S2-31 Feladatműhely képernyő (Pólya-lépések, Saját kód)

- Állapot: Jóváhagyva (implementáció kész, `check` zöld)
- Story: S2-31; spec 3.12, 9.6 S21, 3.8 (nincs büntetés, nincs várakozás)

## Döntés

1. `WorkshopProgress` állapotgép (GL-nélküli, `codeworld.gdx.level`): Megértés → Terv →
   Megoldás 1. rész → Megoldás 2. rész → Visszatekintés. A 2. rész sikeres válasza az 1. rész
   előtt hatástalan (a képernyő úgysem kínálja fel); a visszalépés nem mozgatja vissza
   `maxStep`-et.
2. `WorkshopExport`: `P01/` könyvtár, `P01_input.txt`, `P01_Solve.java`, `P01_solve.py`
   (sablonok megoldás nélkül, `assets/puzzle/templates/` alól).
3. `FileExport` platform-interfész: asztalon a felhasználói könyvtár alatti
   `Stepholm/puzzles/` (a korábbi story-k névadásával egyezően), weben Blob-letöltés,
   Androidon megosztás / Letöltések.
4. Megértés-példa seed: 34 (arany válaszok: 6, 5, 14 – a `WorkshopModelTest` rögzíti).
5. Magyar sorszám-kulcs paraméterezve (`hud.lab.part={n}. rész`, EN `Part {n}`), mert a
   kézzel írt `1. rész` megbukik a számnév-kapun (`I18nBundleTest`).
6. A lépéssáv fülei tömör sötét hátlapot kapnak: az áttetsző sávon a világos háttér
   nyelv- és pozíciófüggő kontraszt-bukást okozott (EN „Solve · Part 1").
7. A Műhely-fül a T03–T06 szintek lapfül-sorában is megjelenik (gyakorlás-fül mintájára);
   a P01 a `Puzzles.all()` alapján a T03–T06 témákat fedi.

## Következmény

- `WorkshopModelTest` (5 teszt): zárolás/visszanyitás, 2. rész nyitása, export-nevek,
  példa-seed arany válaszok, témalefedés.
- Probe `workshop-plan` HU+EN kontraszt- és stretch-kapuval zöld; a kép az S2-12-ben
  kerül a `docs/visual/sprint-2/` alá.
- Perzisztencia a meglévő `Services` pref-API-on (`puzzle.P01.*`, hordozható a mentéssel).
