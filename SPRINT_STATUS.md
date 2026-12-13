# Sprint-állapot

Aktuális sprint: 3 – "Diszpécserközpont: elsőbbségi sor, rendezett minták, kiválasztás; Kihívás mód és ismétlés-ütemező"
Ág: sprint/3 (a sprint/2-ből ágazva, main-merge előtt – 0010 döntés)

| Story | Cím | Agent | Státusz | Megjegyzés |
|-------|-----|-------|---------|------------|
| S3-01 | Elsőbbségi sor: MAX-HEAP-INSERT, HEAP-MAXIMUM, HEAP-EXTRACT-MAX, HEAP-INCREASE-KEY | algo-engineer | DONE | 814 teszt zöld; T10 → ENGINE; CurriculumTest S3-hoz igazítva (indoklás commitban) |
| S3-02 | Minimum és maximum egyszerre (párokban), RANDOMIZED-SELECT | algo-engineer | DONE | 2022 teszt zöld (n=10: 13 összehasonlítás = 3n/2−2 CLRS szerint, nem 15 – story-pontosítás); T11/T12 → ENGINE; CurriculumTest S3-hoz igazítva |
| S3-03 | Kihívás mód core: bemenetprofilok, súlyozott költség, költségvetés | algo-engineer | DONE | 211 új + 3208 + 412 teszt zöld; StepJudge-judgeExecute Object-re szélesítve (T10/T12 nem-tömb inputhoz – S3-07-tel közösen használt hunk) |
| S3-04 | Kihívás mód képernyő | gdx-engineer | DONE | challenge probe-kapu zöld (66/0, 7/7); keretkijelzés magyarul (hud.swaps/probes/diskReads/modularMuls kulcsok); HeapTreeView chip-sorrend javítva (heap-view regresszió zöld) |
| S3-05 | Diszpécser-nézet: hívásfa + rangsor | gdx-engineer | DONE | pq-view probe-kapu zöld (kontraszt 82/0, stretch 8/0); T12-szintekig generator-fallback |
| S3-06 | Ismétlés-ütemező: hibázott témák a Napi gyakorlásban | algo-engineer | DONE | 9 teszt + 30 napos szimuláció zöld; heti seed stabil; SaveGame-körút OK |
| S3-07 | Szintek, tévhitek, kvíz T10-T12 | content-author | DONE | T10–T12 COMPLETE (9+9 kvíz, 8+8 tévhit); provizórikus modellek adoptálva; MANDATORY+pályák S3-01/02-vel összhangban |
| S3-F1 | P08 Fénypanel (K09 állapotter-BFS bitmaszkkal, K10 egyenletrendszer-modell), HU/EN; Technikatér K09-K10 | puzzle-designer | DONE | 10+4+8 teszt + puzzleGate 2 puzzle × 10k zöld; WorkshopModelTest hasSize(2) |
| S3-08 | Probe-képek, lefedettségi riport | gdx-engineer | DONE | challenge + pq-view (EN is) kapu-zöld, coverage T01–T12 COMPLETE, README frissítve |

Státuszok: TODO, IN_PROGRESS, DONE, BLOCKED (ok a megjegyzésben). A story-k a táblázat sorrendjében (függőségi sorrend) készülnek.

Megjegyzések:
- Sprint 2 és 3: minden story kész, a renderekkel összekötve (0028 döntés). S2-25/26/27 DONE (`docs/art/gate-S2.md`,
  `gate-S3.md`: PASS). Hátravan: sprintkapu, review-k, main-merge, `sprint-2` és `sprint-3` tag.
- S4 art: a `docs/art/gate-S4.md` FAIL; a `warehouse_w4`, `post_w1`, `post_w4` plate túl sötét, újra kell renderelni.
- Az S4 story-k (`stories/S4-*.md`) elkészültek (tervezés), implementálásuk a Sprint 3 után,
  `sprint/4` ágon indul.
- A Sprint 1 lezárva: tag `sprint-1`, review: `docs/sprints/S1-review.md`.
