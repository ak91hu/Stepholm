# 0017 – T04–T09 Jóslás-csalik: Misconception-bővítés per-kind kérdésekkel (S2-11)

Dátum: 2026-12-12 · Story: S2-11 (content-author) · Állapot: elfogadva (implementálva)

## Kontextus

A 0014/5–6 szerint nincs `Misconception`-bővítés, és a szintek (S2-11) a `Choice`-csaliket
(lépés-opciók) meg a MERGE_SOURCE-válaszokat használják. A `Choice`-minta (lépések mint
opciók, `Task.choices`) a generátorok (S2-15–S2-17) útja: a szint-Jóslásba emelése új
opció-, ítélet- és képernyő-típust kért volna (`PredictionSet.Option` lépésekkel,
`StepJudge`-ág, S07-kártya), miközben a meglévő S06/S07-képernyő (`ArrayLevelScreen`)
és a `StepJudge`–`Misconception`–`buggy.<ID>.explain` lánc int-válaszokra épül.

## Döntés

1. A `Misconception`-enum 14 új tagot kap (`MERGE_TIE_RIGHT` … `BUCKET_FIXEDINDEX`),
   amelyek `titleKey`/`explanationKey` metódusa a modellek saját `buggy.<ID>.title`
   és `buggy.<ID>.explain` kulcsaira mutat (egyetlen forrás a
   `misconceptions_{hu,en}.json`-ban). A T03 négy kézi modellje és opciói változatlanok;
   a bővítés csak új konstans, a meglévő viselkedést nem érinti.
2. A T04–T09 szintek a trace saját per-kind döntéseit kérdezik (`MERGE_SOURCE`,
   `HEAP_LARGEST`, `HEAP_BUILD_NEXT`, `PIVOT_SIDE`, `PARTITION_RESULT`,
   `COUNT_CUMULATIVE`, `COUNT_POSITION`, `RADIX_POSITION`, `BUCKET_INDEX`).
   Minden rossz opciót a `game.BuggyDecoys` vezet le az S2-14 infrastruktúrával
   (`SortingBuggyModels.forTopic` + `firstDifference`): csak olyan kérdés kerül be,
   amelyre legalább egy modell valódi lépéséből van csali (helyzeti szabály
   egyező visszalépett állapottal, illetve sorrendi szabály: edénydobások,
   BUILD-hívások, azonos elem helyezése, partíció-keret). Kézzel kitalált rossz
   opció nincs.
3. Amire egyetlen modell sem tér el, azt nem kérdezzük: `MERGE_SPLIT` soha
   (a felezésen egyik modell sem változtat). A T04-L1 (különböző kulcsok) és a
   T09-L1 (n = 10, ahol a FIXEDINDEX azonos) Jóslás módban nulla kérdést tesz fel;
   ezt a `SortingLevelsTest.textbookLevelsWithoutTiesAskNothing` rögzíti.
   A T06-L3 nem rendezett, hanem fordított bemenet: a rendezetten a pivot a
   helyén maradna, így nem lenne csali; a fordított a kötelező „minden elem > x”
   esetet hozza, kiegyensúlyozatlansággal.
4. Végrehajtás szintenként: T04 `{Copy}`, T05/T06 `{Swap}`, T07/T08
   `{Count, WriteAt, Copy}`, T09 `{BucketAppend, LoadAt, StoreAt, WriteAt, Copy}`;
   az ítélet a téma modelljeivel (`judgeExecute`) magyaráz.

## Érvényesítés

`SortingLevelsTest`: szintleltár, CLRS-ábrák, kötelező esetek, minden kérdezett
döntéshez nem üres, valódi lépésekből jövő csali (jelölt, nem egyenlő, a modell
tényleg eltér), EXECUTE-végigjátszás és modellenkénti attribúció, pszeudokód
sorszám-paritás (12 eljárás), RANDOMIZED-terms, `{line}`/`{line2}` formázás.
`I18nBundleTest`: 21 tévhit-elem, `SortingBuggyModels`-kulcsok, `code.<PROC>`-sorok.
`CurriculumTest`/`CoverageReportTest`: T04–T09 PLAYABLE.
