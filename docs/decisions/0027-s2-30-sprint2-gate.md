# 0027 – S2-30 Sprint 2 kapu: COMPLETE-bizonyíték, tanítási terv, szimuláció

- Állapot: Jóváhagyva (implementáció kész, `check` zöld, kapu a tanítási terv
  jóváhagyására vár – az a felhasználóé, S2-20)
- Story: S2-30; spec 2. (COMPLETE), 5.9 (kapuk), 10. fejezet (S2: T01–T09 = COMPLETE)

## Döntés

1. `Evidence` bővül: `generatorClass` + `generatorTestClass` (végtelen generátor és a
   10 000 seedes tesztosztálya), `executeLevelIds` (a katalógusbeli EXECUTE-szintek;
   üres = „nincs végrehajtható algoritmus” jelzés, T01/T02, 0008/7).
2. `GateCheck` COMPLETE-szabályai (csak COMPLETE-követelménynél): (a) a katalógus
   EXECUTE-szintjei (`CurriculumGate.executeLevels`) és a deklarált lista kölcsönösen
   fedi egymást (az üres–üres a legitim nincs-végrehajtható eset); (b) `QuizCounts`
   (HQ/EN bank, tesztelhető interfész) témánként ≥ 3 kérdés nyelvenként; (c) a generátor
   betölthető és a teszt-XML-je zöld.
3. D2-feltételek (sprint ≥ 2): a `docs/decisions/*teaching-plan*.md` FEJLÉC-státusza
   `Állapot: Jóváhagyva` kell legyen (a törzsszövegbeli folyamat-minta nem számít –
   ez egy hamis átmenetet is elkaszált); `AdaptiveSimulationTest` XML zöld és
   `core/build/reports/adaptive-sim.json` sávon belül (`bandOk`, `thetaOk`, minden
   `meanP` 0,70–0,85).
4. `CoverageRegistry.current()`: T01–T09 → COMPLETE teljes bizonyítékkal
   (generátoronként: T01 Efficiency, T02 Asymptotic, T03 InsertionSort, T04 MergeSort,
   T05 HeapSort, T06 QuickSort, T07 CountingSort, T08 RadixSort, T09 BucketSort;
   T01/T02 EXECUTE-lista üres).
5. `SeededRandom` (`codeworld.util`): a TeaVM 0.15.0 osztálykönyvtárában nincs
   `java.util.SplittableRandom` (csak a `nextInt`/`nextInt(bound)` volt eddig
   véletlenül elérhető útvonalon kívül), ezért a böngészős build az első elérhető
   generátor-hívásnál elbukott (`practice-yard`, `workshop-plan` probe-ok).
   A javítás saját SplitMix-implementáció, amely a JDK 17 `SplittableRandom`
   pontos mása (azonos mag-keverés, azonos elutasításos korlát-kezelés):
   `SeededRandomTest` 15 differenciális esettel, 10 maggal és minden használt
   metódussal (köztük a 4·10¹⁴-es korláttal) bizonyítja a bitegyezést.
   Következmény: a webes build mindkét backenden zöld, a játéktartalmak
   (sejtek, arany válaszok, szimulációs sáv) változatlanok – a teljes `check`
   (10k-seedes generátortesztek, puzzleGate, példa-seed aranyak) ezt fedi.
   Az `InputGenerator` és a `package-info` a `SeededRandom`-ra hivatkozik
   (SplittableRandom-kompatibilis folyam).

## Következmény

- `GateCheckTest`: ál-regiszter + ál-kvízszámok minden új hibasorra (hiányzó kvíz,
  hiányzó/phan­tom EXECUTE-szint, hiányzó generátor, jóvá nem hagyott terv, bukó
  szimuláció) és egy teljes átmenő esetre; `CurriculumTest` T01–T09 COMPLETE-re
  frissítve (a jelentés-számokkal együtt: NONE 38, COMPLETE 9).
- `sprintGate -Psprint=1` továbbra is zöld (S1-követelmény: csak T03 PLAYABLE).
- `sprintGate -Psprint=2` a tanítási terv jóváhagyásáig
  `GATE FAIL: teaching plan not approved` üzenettel áll meg; minden más kapufeltétel
  (bizonyíték, kvíz, generátor, szimuláció, probe-képek) zöld.
