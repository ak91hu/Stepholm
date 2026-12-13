# 0022 – Végrehajtás-interakciók a képernyőn (S2-02)

Dátum: 2026-12-12 · Story: S2-02 (gdx-engineer) · Függ: S2-01, S2-07 (kész)

## Helyzet

A core EXECUTE-szabályai készen álltak (S2-01: `PlayerAction`, `act`, `undo`,
tévhit-magyarázatok), de a képernyő csak WATCH/PREDICT-et tudott: nem volt
gesztus→akció leképezés, visszajelzés, vissza-vonás és módválasztó.

## Döntés

1. `ExecuteMapper` (tiszta, JVM-tesztelt): koppintás → `(tömb, index)` cella;
   megerősítés → `PlayerAction` az elvárt lépés típusából (csere sorrendfüggetlen:
   egyező halmaznál az elvárt sorrend; Write értéke az állapotból; regiszter az
   elvárt lépésből; Copy/BucketAppend tömb-egyeztetéssel). Hiányos gesztusra null
   (nincs ítélkezés). Kiemelés = pontosan a játékos koppintásai (S08: a lépés
   előtti célkiemelés nem árulja el a választ — 200 seedes tulajdonságteszt).
2. Képernyő (`ArrayLevelScreen`): koppintás (kijelölés ki/bekapcsol), húzás
   (elengedéskor a pár azonnal ítélve; érvénytelen ejtés = a chip eltűnik, az
   állapot sosem mozdult), billentyűk (←/→ választás, Space jelölés, Enter
   elhelyezés, U vissza, H tipp, számok + Enter WriteAt-érték, Tab
   módváltás, C kódpanel). Helyes: animált lejátszás (`TracePlayer.playStep`,
   ami nem nyúl a sessionhöz) + lépéshang + `predict_ok` + toast 1,6 s. Hibás:
   nincs állapotváltozás, `predict_fail` + haptika + piros keret + tévhitkártya
   a modell nevével és magyarázatával (gombbal zárható, 0,2 s késleltetéssel).
   Visszavonás csak az utolsó lépésre (`execCanUndo` jelző). Tipp 3 szinten a
   meglévő `hint.<téma>.<1-3>` kulcsokkal.
3. Módválasztó a szintképernyőn mindhárom módban (közös `drawTabs`: kérdés és
   narráció kompakt, EXECUTE-oldal teljes leírással). Zárolás: EXECUTE csak ≥1
   csillagnál (bármely pontozott módból); a zárolt fülön a feltétel kiírva
   (`mode.EXECUTE.desc` + `mode.locked`). Nulladik új i18n-kulcs (a helyesírás-kapu
   miatt; a súgó az EXECUTE-leírást mutatja).
4. Hangok: csere `step_swap`, eltolás `step_shift`, emelés `step_probe`, írások
   `step_write`, számlálás `step_modmul`, edénybe dobás `step_split`, kijelölés
   `step_cell`. Külön diegetikus rail-SFX nincs a katalógusban (a rail-hangok
   zenei stemek), a mozgást a lépéshangok fedik.
5. T03 EXECUTE-módok: `LevelCatalog.array` → ALL_PLAY (a S2-02 a T03–T09-et kéri:
   kulcs fel/le, eltolás). A `LevelCatalogTest` T03-mód asserts frissítve —
   a teszt a történet előtti dizájnt rögzítette, a story az irányadó (a commit
   üzenet indokolja).
6. Érintési célok ≥48 u: sávcellák ≥62 u, számjegy-gombok 58×50 u, U-gomb 96×88 u
   (tervezési egységben mérve).
7. Próba: `--probe=level-execute` (T04-L1 EXECUTE, első AWAITING_ACTION) zöld;
   a lapok miatt újrarenderelt `level-watch/predict/feedback/correct/result`
   és `merge-view/heap-view` is zöld (mellékhatás: szűk sorokban a jelvényszám
   mérete és színe az állapothoz igazodik — sötét bronzon világos szám).

## Következmény

- Új: `ExecuteMapper` (+ `ExecuteMapperTest`: minden lépéstípus, horgony-találat,
  200 seed), `TracePlayer.playStep`, EXECUTE-réteg a képernyőn (bevitel, lapok,
  kártya, számjegy-pad, vissza, tippek), `level-execute` probe; érintett:
  `Hud.stripCell`, `AuxStripView.cellRect`, `BucketStripView.padHit`,
  `LevelCatalog` (T03-módok) + tesztje.
- `./gradlew check` zöld; 8 probe-kép kapu-zöld.
