# Sprint 4 – review: „Raktárváros és Postahivatal: alapvető adatszerkezetek és a teljes hasítás-fejezet"

Állapot: kód, tartalom és render kész (2026-12-13); `sprintGate -Psprint=4` zöld (SPRINT GATE PASSED: S4).

## Mi készült el

- **Dinamikus halmaz, verem/sor, lista** (S4-01, S4-02, S4-03): `DynamicSet`/`Operation` kártya-keret
  (`SortedArraySet`), `ArrayStack`/`ArrayQueue` (körkörös fej/vég, OVERFLOW/UNDERFLOW állapotlépés),
  őrszemes kétirányú `SentinelList` (LIST-SEARCH/INSERT/DELETE, mutatónkénti régi/új érték);
  generátorok T13–T15 (10k seed, 0 fallback).
- **Tömbös objektumok, gyökeres fák** (S4-04, S4-05): `ArrayObjects` (több- és egytömbös,
  ALLOCATE/FREE-OBJECT, OUT_OF_STORAGE állapotlépésként), `LeftChildRightSibling` (fokszámos fa →
  bal-gyerek/jobb-testvér, csúcsonkénti ENCODE-lépések); generátorok T16–T17 (10k seed, 0 fallback).
  Döntés: 0029 (T17 fokszám: belső csúcs 1–5, levél 0 gyerekkel).
- **Hasítás-fejezet** (S4-06): `DirectTable`, `ChainedTable` (α-számítás), `DivisionHash` +
  `MultiplicationHash` (m = 2^p csapda elutasítva, felső p bit), `LinearProbing` + `QuadraticProbing`
  (körbefordulás, elsődleges csomósodás), `DoubleHashing` (h₂ relatív prím); közös `HashGenerator`
  T18–T22-re (10k seed/téma, 0 fallback).
- **Nézetek** (S4-07, S4-08): `ListView` (csomópont-dobozok + nyilak + memóriatömb-sáv, borostyán
  aktív átkötés, áthúzott régi érték), `HashView` (rekeszsor láncokkal, sorszámozott kipróbálás,
  körbefordulási nyíl, h₂-felirat, α-kijelzés, S08-szabály: célrekesz csak a kipróbálás után).
  `list-view` + `hash-view` probe kontraszt/stretch kapuval zöld; `rail_game` fallback (raktár- és
  postahivatali plate még nincs bekötve).
- **Tartalom** (S4-09): T13–T22 × L1–L3 (30 szint; T18/T20 csak WATCH+PREDICT, 0027-minta),
  20 futtatható tévhit-modell, 30+30 kvízkérdés arany-számítással; T13–T22 → COMPLETE
  (T18/T20 `executeLevelIds=[]` jelzéssel). Döntés: 0030 (tartalom-konvenciók).
- **Feladatműhely** (S4-F1): P03 Levélútvonalak (K11, arany adatok a `gen_sorters` prototípusból:
  46610915752 / 3065283702), P05 Csomagszámok (K02), P06 Rakodótér (K03); `puzzleGate` 5×10k zöld.
- **Kapuk** (S4-10): `list-view`, `hash-view`, `hash-view_en` probe-képek (S4-09 utáni újragenerálás
  valódi címekkel), `curriculum-coverage.md` (T01–T22 COMPLETE), README (Raktárváros, Postahivatal).

## Mérőszámok

| | |
|---|---|
| Tesztek | core 20399 – mind zöld (köztük 10k-seedes generátortesztek minden új témára) |
| `core` lefedettség (JaCoCo) | sor ≥ 90 %, ág ≥ 80 % (`check` része, zöld) |
| Probe-képek | `docs/visual/sprint-4/`: `list-view`, `hash-view`, `hash-view_en`; kontraszt ≥ 4,5 : 1, nyújtás ≤ 2,0× |
| Tananyag-lefedettség | `docs/curriculum-coverage.md`: T01–T22 COMPLETE (COMPLETE: 22, ENGINE: 0, NONE: 25) |
| Feladatműhely | `puzzleGate`: 5 feladat × 10 000 seed zöld |
| Sprint-kapu | `sprintGate -Psprint=4`: SPRINT GATE PASSED: S4 (skip kapcsolók nélkül) |

## Ismert korlátok

- S4 art: `docs/art/gate-S4.md` FAIL – `warehouse_w4`, `post_w1`, `post_w4` túl sötét, újra-renderre vár
  (külön folyamat); a nézetek addig `rail_game` fallbackkal futnak.
- Sprint 2 és 3: `sprintGate -Psprint=2/-Psprint=3` a webDist-eltérés (art-folyamat írja az
  asseteket) miatt még nem futott le zölden; S3-review, `main`-merge, `sprint-2`/`sprint-3` tag
  hátravan.
- D3, az anyanyelvi átnézés (kvíz és tévhitek) továbbra is nyitott (S2-review óta).
- Eszköz (Android-készülék) továbbra sincs: az új nézetek készülék-tesztje elmaradt.
