# 0018 – Adaptív motor: előfeltétel-zár, kötelező esetek, készségkulcs

Dátum: 2026-12-12 · Állapot: elfogadva · Story: S2-18 (sáv: D2, algo-engineer)

## 1. T09 T15-ös előfeltétele

A 12. fejezet szerint T09 előfeltétele T03 és T15; T15 (láncolt listák) csak a 4. sprintben
jön (0008/8: a mesterszint-zárolás T09-re a T15 megjelenéséig nem érvényes). Az
`AdaptiveEngine.PREREQUISITES` ezért T09-re csak T03-at ír elő. Amikor a 4. sprint
leszállítja T15-öt, a térkép `List.of("T03", "T15")`-re bővül; addig a T09 gyakorlása
T03 3. tudásszintjével nyílik. A tartalmi oldal (átvételi lap, mesterszint-kritérium)
az S2-20 tanítási terve; a motor csak az unlocked-szűrést végzi.

## 2. T01/T02 3. tudásszintje

T01-nek és T02-nek nincs végrehajtható algoritmusa (0008/7): a Végrehajtás helyett
pontos lépésszám-jóslat, illetve növekedési verseny adja a 3. szintet. A motor a
mentett szintet adottnak veszi (előfeltétel: szint ≥ 3); a 3. szint elérésének
szabályát az S2-20 tanítási terv rögzíti, nem a motor.

## 3. Kötelező esetek a motorban

A `MANDATORY` táblázat a 12. fejezet „Kötelező esetek” oszlopa, kiegészítve a 4.7
táblázat kikényszeríthető eseteivel (ezek ugyanazon `Case` enumok tagjai, pl. T03-ra
SORTED_PREFIX/REVERSED/ELEMENT_STAYS). A motor egyszerre egy le nem fedett esetet
kényszerít (`mustCover` egyelemű, kanonikus névsorrendben az első), mert több eset
együttes kényszerítése egyes témáknál ellentmondásos bemenetet kívánna. A 4. szint
teljes ellenőrzése (minden kötelező eset fedése) későbbi sprint feladata; a
`PracticeSession` minden feladat fedett eseteit bejegyzi a `MasteryTracker`-be.

## 4. Készségkulcs és n-létra

Készség = téma × döntéstípus (3.5): a kulcs `TÉMA/TÍPUS` (pl. `T03/COMPARE_SHIFT_SWAP`),
a típus az, amit az adott generátor a b-becsléshez használ (`GeneratorRegistry`).
A motor a jelölt nehézségeket nem képletből, hanem a legenerált feladat valódi
`Task.b()` értékéből számolja; a létra témánként a 4.7/12. szerinti n-tartományt
járja be kettesével (plusz a maximum). A 3.5 számai (`AdaptiveModel`, `SkillState`,
sáv, K-ütemezés) változatlanok.
