# 0032 – Átnézés a specifikáció szerint (1–4. sprint)

Dátum: 2026-12-13. Kiindulás: az 1–4. sprint minden story-ja DONE volt, de a párhuzamos sávok (spec 10., P/A/D) több
elemét egyik story sem készítette el, vagy csak a core-ban létezett, képernyő nélkül.

## Pótolva

| Spec | Hiány | Megoldás |
|---|---|---|
| S12 | a kvízbank kérdései a játékból nem voltak elérhetők | `QuizSession` (esedékes kártyák előre), `QuizScreen` |
| S18, D3 | a `RepeatScheduler`-t semmi nem hívta; a mentés eldobta az állapotát | `TodayScreen`, `Services.recordPlay/closeBlock`; minden válasz és pálya eteti az ütemezőt |
| S17, D3 | nem volt Végtelen műszak | `PracticeSession.shift`: vegyes témák, 3 biztonsági pont, összegzés, rekord |
| 3.4, D4 | a Heti kihívásból csak a seed volt meg | `PracticeSession.weekly`: 10 feladat, kizárólag a hét seedjéből; témahét = egy szektor témái |
| S20, D4 | nem volt Téma-részletek | `TopicScreen`: tudásszint, invariáns, kötelező esetek, θ, felejtési görbe, kapcsolatok |
| S16, P3 | nem volt mentési kód | `SaveCode` (ellenőrző összeggel), másolás és betöltés a Beállításokban |
| P4 | nem volt offline mód a weben | `sw.js`: a betöltött fájlok buildenként saját gyorsítótárból jönnek |
| S02 | nem volt Folytatás | a legutóbbi pálya és mód a főmenü első sora |
| 9.3 | minden szektor a Rendezőpályaudvar fényállapotát mutatta | `CodeWorldGame.worldState(Sector)` |
| 3.11 | kézzel írt „a(z)” és elavult „első két szektor” szöveg | számnév-formázó, javított szöveg |

Javított hibák: `GeneratorRegistry.topics()` sorrendje JVM-enként változott (a heti kihívás gépenként más lett volna);
a gyakorlópálya rekurziós fája feladatváltás után az előző feladatot mutatta.

## Értelmezések

- A tudásszint csökkenése 7 nap elmaradás után **levezetett** (`RepeatScheduler.shownLevel`): a megszerzett szint a
  mentésben marad. Így egyetlen sikeres ismétlés visszahozza, és a ráépülő témák nem záródnak vissza (3.3: „nem büntet”).
- Egy téma stabilitását naponta csak az első gyakorlás mozdítja; a többi felfújná az S értékét.
- A nap adagja az ismétlés és az új lépcsőfok; a kihívás kihagyható, a sorozat nélküle is nő. Még nem látott témát a terv
  csak akkor nyit, ha az ismétlések mellett belefér a 15 percbe.

## Nyitva marad

- **Kiegészítés lépcsőfok**: a 0008-as döntés szerint nincs `Mode` értéke és story-ja; a jóváhagyott tanítási terv e nélkül érvényes.
- QR a mentési kódhoz; a Folytatás a pályát nyitja meg, nem a megszakított lépést (S02).
- Play Asset Delivery: az AAB 162 MB, a 200 MB-os alapkorlát alatt, ezért most nem szükséges.
- Elrendezési osztályok (9.7): a képernyők egységes, arányosan méretezett vásznat használnak; külön Kompakt elrendezés nincs.
- A 2–4. szektor a Rendezőpályaudvar zenéjét és ambiensét használja (A3, A4 hangjai hiányoznak).
- Kvíz: témánként 3 kártya (S2-10) az S12-ben kért 6 helyett. Anyanyelvi átnézés (D3) nyitott.
