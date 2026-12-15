# Sprint 5 – review: „Erdő: bináris keresőfák, piros-fekete fák, augmentált fák"

Állapot: kód, tartalom és render kész (2026-12-15); `sprintGate -Psprint=5` zöld (SPRINT GATE PASSED: S5).

## Mi készült el

- **BST-alapok** (S5-01, S5-02): `BinarySearchTree` (INORDER/PREORDER/POSTORDER, SEARCH,
  MINIMUM/MAXIMUM, SUCCESSOR/PREDECESSOR, látogatásonként egy trace-lépés),
  `BstInsertDelete` (INSERT + háromesetes DELETE a 2. kiadás szerinti rákövetkező-másolással);
  generátorok T23–T26 (10k seed, 0 fallback).
- **Piros-fekete fa** (S5-03): `RedBlackTree` (LEFT/RIGHT-ROTATE saját frame-ben, RB-INSERT +
  mindhárom tükrözött FIXUP-eset); `rbOk` minden beszúrás, `stepOk` minden lépés után
  (a teljes invariáns köztes egyírásos lépésekben nem teljesíthető — Javadocban
  dokumentálva, S4-04-minta). Generátorok T27 (forgatás, INDEX_ADDRESS) és T28
  (FIXUP-eset-azonosítás, CASE_IDENTIFICATION).
- **Augmentált fák** (S5-04, S5-05): `OrderStatisticTree` (size-mező forgatásokban is,
  OS-SELECT/OS-RANK), `IntervalTree` (max-mező, INTERVAL-SEARCH leereszkedési
  Note-lépésekkel); generátorok T29 (INDEX_ADDRESS) és T30 (COMPARE_SHIFT_SWAP).
- **Nézetek** (S5-06, S5-07): `TreeView` (réteges auto-layout, forgó hármas kiemelve,
  RB-színezés, size/max chipek, intervallum-címkék; a forgás közbeni átmeneti leválást
  a belépési állapotból olvasott konstans trió kezeli), `TreeExecute`
  (DIRECTION/FIXUP_CASE/ROTATION választások S2-01-szabállyal). `tree-view` +
  `tree-execute` probe kontraszt/stretch kapuval zöld; `rail_game` fallback (erdei plate
  még nincs bekötve).
- **Tartalom** (S5-08): T23–T30 × L1–L3 (24 szint, mind végrehajtható — még a csak-olvasó
  bejárások is link-írást végeznek, így nincs 0027-jelzés), 16 tévhit-modell
  (tükrözött/lapított párok), 24+24 kvízkérdés arany-számítással; T23–T30 → COMPLETE.
  Döntés: 0031 (erdei tartalom-konvenciók).
- **Feladatműhely** (S5-F1): P10 Magszóródás (K06: memoizált DFS vs. táblázatos DP,
  naiv ≥ 7,6·10¹⁰) + P11 Rakománypakolás (K12: branch-and-bound vs. részhalmaz-DP,
  naiv = 12¹²); `puzzleGate` 7×10k zöld, példa-aranyak kézzel ellenőrizve.
  Megjegyzés: a story mindkét feladatot az Erdő szektorba teszi, pedig a K-táblázat
  szerint K06 a Tervezőirodához, K12 a Raktárvároshoz tartozik.
- **Kapuk** (S5-09): `tree-view`, `tree-view_en`, `rb-rotate` (a `SprintPlan` ezt is kéri —
  minimális probe-bekötés), `tree-execute` probe-képek (S5-08 utáni újragenerálás valódi
  címekkel), `curriculum-coverage.md` (T01–T30 COMPLETE), README (Erdő).

## Mérőszámok

| | |
|---|---|
| Tesztek | core 20 484 – mind zöld (köztük 10k-seedes generátortesztek minden új témára) |
| `core` lefedettség (JaCoCo) | sor ≥ 90 %, ág ≥ 80 % (`check` része, zöld) |
| Probe-képek | `docs/visual/sprint-5/`: `tree-view`, `tree-view_en`, `rb-rotate`, `tree-execute`; kontraszt ≥ 4,5 : 1, nyújtás ≤ 2,0× |
| Tananyag-lefedettség | `docs/curriculum-coverage.md`: T01–T30 COMPLETE (COMPLETE: 30, ENGINE: 0, NONE: 17) |
| Feladatműhely | `puzzleGate`: 7 feladat × 10 000 seed zöld |
| Sprint-kapu | `sprintGate -Psprint=5`: SPRINT GATE PASSED: S5 (skip kapcsolók nélkül) |

## Ismert korlátok

- Erdei plate nincs bekötve (`assets/plates/`-ben csak dispatch/map/post/rail/warehouse);
  a nézetek `rail_game` fallbackkal futnak.
- Sprint 2 és 3: `sprintGate -Psprint=2/-Psprint=3`, S3-review, `main`-merge, `sprint-2`/`sprint-3`
  tag továbbra is hátravan.
- A tesztgépen ~6 GB RAM mellett a konkurens Gradle-buildek időnként korrumpálják a
  `build/`-könyvtárat (bináris test-eredmények, félbeírt osztályok) — tiszta futtatással
  minden zöld; érdemes sorosítani a párhuzamos buildelő ügynököket.
- D3, az anyanyelvi átnézés (kvíz és tévhitek) továbbra is nyitott.
- Eszköz (Android-készülék) továbbra sincs: az új nézetek készülék-tesztje elmaradt.
