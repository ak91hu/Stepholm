# 0013 – P01 Java-generátor: SplittableRandom, arany adatok a prototípusból

Dátum: 2026-12-12 · Story: S2-F2 · Állapot: elfogadva

## Helyzet

A `tools/puzzles/workshop.py` prototípus Python `random`-jával állítja elő a P01 bemeneteit,
a spec 4.4 viszont minden véletlenre `SplittableRandom(seed)`-et ír elő (lásd még a 0008-as
döntés 11. pontját).

## Döntés

1. A Java `Tracks.generate` `SplittableRandom(seed)`-et használ; a Python `random`-folyamot
   nem utánozzuk. A sorsolás sorrendje a prototípuséval azonos (foglalásonként: kezdőpont,
   hossztört, hosszkategória; majd a lekérdezések), de a két folyam bitre nem egyezik –
   nem is kell egyeznie, mert a helyesség nem a folyam azonosságán, hanem a két független
   megoldás egyezésén múlik.
2. A prototípus példa- (`seed 9, n = 6, q = 8, span = 60`) és teljes bemenete
   (`seed 20261201, n = 240, q = 1500, span = 4,0 · 10¹⁴`) tesztfixtúra
   (`core/src/test/resources/puzzles/P01_example.txt`, `P01_full.txt`); a válaszokat
   (példa: 5 / 14; teljes: 1229 / 5 078 741 401 448) és a műveletszámokat a Java-megoldásoknak
   pontosan vissza kell adniuk.
3. A műveletszámlálás szabálya a prototípusé: rendezés `n · bitLength(n)` felső becsléssel,
   minden meglátogatott intervallum, esemény és rés 1, minden bináris keresés
   `bitLength(összevontak száma)`. A „hatékony 2206” a 2. rész saját számlálója (saját
   összevonási költséggel, ahogy a prototípus `p2_fast`-számlálója): a példán 27, a teljes
   bemeneten 2206. A `ReferenceSolver` ezzel szemben egyszer von össze, ezért a teljes
   számlálója a teljes bemeneten `p1_fast + p2_fast − összevonás` (a kapu arányához ez számít).
4. A 2. rész naiv útja képletből: `vonalhossz · foglalások száma` (teljes: 9,6 · 10¹⁶);
   a kapu ezt veti össze a hatékony számlálóval.

## Következmény

- A `PuzzlesP01Test` a fixtúrák SHA-256-ját is rögzíti; a fixtúra kézzel nem szerkeszthető,
  csak a prototípusból újragenerálható.
- Későbbi feladatok (P02–P12) ugyanezt a mintát követik: saját generátor, prototípus-fixtúra,
  két megoldás, képlet-naiv.
