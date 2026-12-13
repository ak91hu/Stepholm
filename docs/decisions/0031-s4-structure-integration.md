# 0031 – S4 beépítése: a T13–T22 pályák játszhatóvá tétele

- Állapot: Jóváhagyva (implementáció kész)
- Story: S4-07, S4-08, S4-09; visszahatás: S2-02, S2-19, S3-04
- Felülírja a 0030 döntés 4. pontját és a `CodeTrack`-ről szóló következményét

## Miért kellett

A 4. sprint algoritmusai helyesek voltak és minden teszt zöld volt, a pályákat mégsem lehetett végigjátszani:

1. Végrehajtás és Kihívás módban minden `Write` lépést hibásnak ítélt a játék, mert az `ExecuteMapper` a bal
   szomszéd értékét várta (ez csak a beszúró rendezés eltolására igaz). Ugyanez a T10-et is érintette.
2. A lista, a tárhely, a fa és a láncolt tábla mutatócellái nem voltak érinthetők, NIL-t nem lehetett beírni.
3. A 13 új eljárásnak egyetlen összefoglaló sora volt pszeudokód helyett.
4. A T14–T17 és a T20 Jóslás módja kérdés nélkül pergett le.
5. A T10 és a T13–T22 Gyakorlása egyetlen, mindig helyes „Call” opciót adott.
6. A próbajáték (`--probe=smoke`) a megoldókulcsból léptetett, ezért ezekből semmit nem vett észre.

## Döntés

1. **Következő lépés kérdés** (`StepQuestions`): a referencia és a hibás modell ugyanazt a műveletsort futtatja,
   ezért a j-edik művelet a j-edikkel vethető össze; az első eltérő látható változás a kérdés. A jó válasz a
   referencia lépése, minden rossz egy modell valódi lépése („itt véget ér a művelet” is lehet). Ezt használja a
   T14–T17 és T20 Jóslása, valamint a T10 és T13–T22 Gyakorlása.
2. **Pszeudokód** (`StructureTrack`): műveletenként egy tankönyvi eljárás, 39 darab. Ahol a trace sorrendje
   eltér a könyvétől (verem: előbb az írás, aztán a tető), a kiírt sorok a trace sorrendjét követik.
3. **Számozás**: T13–T14 egytől, mint a tankönyvben. T15–T22 a valódi címet mutatja nullától, mert a mutatók és a
   hasító függvények ezt az értéket tárolják, illetve adják.
4. **Előkészítés**: a kezdőtartalom felépítése soha nem a játékos dolga; Végrehajtás és Kihívás módban magától lefut.
5. **Önmagával vett csere** (`Swap(i, i)`) nem játékoslépés: ujjal nem végezhető el, ezért magától lefut (T06).
6. **Tudásszint**: ahol nincs végrehajtható algoritmus (T01, T02, T18, T20), a hibátlan, tipp nélküli Jóslás adja a
   3. szintet. Enélkül minden ráépülő téma Gyakorlása örökre zárva maradt. A T13–T22 előfeltételei és a T09 → T15
   előfeltétel (0018: „a 4. sprintig elengedve”) a spec 12. fejezete szerint élnek.
7. **Plate-ek**: a raktár és a posta renderjei bekötve. A három túl sötét állapot (`warehouse_w4`, `post_w1`,
   `post_w4`) helyett az újrarenderelésig a következő világosabb jelenik meg (`SidingLayout.plateWorld`).
8. **Próbajáték**: a játékos lépéseit a `TouchPlayer` a beviteli rétegen át, érintéssel teszi meg. Olyan pálya,
   amely kézzel nem fejezhető be, ezután megállítja a próbát.

## Tartalmi javítások

- `LIST_REVERSED_RELINK` a törlés két írásának sorrendjét hibának mondta, pedig az felcserélhető. A modell most a
  beszúrás valódi hibáját játssza: a fej átírása az új elem bekötése előtt.
- `DOUBLE_DOUBLE_STEP` azt állította, hogy kétszeres lépéssel a sorozat nem fedi le a táblát; prím m-nél lefedi.
- `STACK_CLEAR_ON_POP` a tető alatti részt mondta a vermen kívülinek.
- Új modellek: `SET_DELETE_GAP`, `DIVISION_QUOTIENT`, `DIVISION_FROM_ONE`, `MULTIPLICATION_LOWER_BITS`.
- Kvíz: T14-Q3, T16-Q1, T16-Q3, T17-Q2, T20-Q3, T22-Q1, T22-Q3 indoklásai.
- T20-L2 szorzója 77 helyett 159 (≈ 0,618 · 2⁸): a réginél az r₀ felső és alsó bitjei egyeztek, így a pálya
  éppen azt nem tudta megmutatni, amiről szól.

## Megváltoztatott tesztek

A régi viselkedést rögzítették: `StructuresLevelsTest` (nincs kérdés T14–T17-en), a hét generátorteszt (egyetlen
opció), `ExecuteMapperTest` (nem eltolás jellegű írás), `AdaptiveEngineTest` (T09 a T15 nélkül),
`I18nBundleTest`, `CodeTrackTest` (darabszám), `QuizBankTest` (T14-Q3, T20-Q3), `StructuresBuggyModelsTest`.
A `ListViewTest` a `ListView` kiváltásával megszűnt, helyette a `StructureViewTest` ellenőriz.
