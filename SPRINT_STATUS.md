# Sprint-állapot

Aktuális sprint: 4 – "Raktárváros és Postahivatal: alapvető adatszerkezetek és a teljes hasítás-fejezet"
Ág: sprint/4 (a sprint/3-ból ágazva, main-merge előtt – 0010 döntés mintája)

| Story | Cím | Agent | Státusz | Megjegyzés |
|-------|-----|-------|---------|------------|
| S4-01 | Dinamikus halmaz interfész és műveletkártyák | algo-engineer | DONE | 811 + 5 teszt zöld; T13 → ENGINE (regiszter, MANDATORY, LADDERS, GeneratorRegistry) |
| S4-02 | Verem és sor tömbben (körkörös sor, túl-/alulcsordulás) | algo-engineer | DONE | T14 → ENGINE; `check` zöld |
| S4-03 | Kétirányú láncolt lista őrszemmel: LIST-SEARCH, LIST-INSERT, LIST-DELETE | algo-engineer | DONE | T15 → ENGINE; `check` zöld |
| S4-04 | Objektumok tömbös ábrázolása: több- és egytömbös, ALLOCATE-OBJECT, FREE-OBJECT | algo-engineer | DONE | T16 → ENGINE; `check` zöld |
| S4-05 | Gyökeres fák: bal-gyerek, jobb-testvér ábrázolás | algo-engineer | DONE | T17 → ENGINE; `check` zöld |
| S4-06 | Hasítás: közvetlen címzés, láncolás, osztó és szorzó módszer, lineáris és négyzetes kipróbálás, dupla hasítás | algo-engineer | DONE | T18–T22 → ENGINE; `check` zöld |
| S4-07 | Mutató-nézet (csomópontok + nyilak + memóriatömb) | gdx-engineer | DONE | a 0031 review újraírta: érinthető ábra + raktárjelenet |
| S4-08 | Postahivatal-nézet (rekeszek, láncok, kipróbálási sorozat) | gdx-engineer | DONE | a 0031 review újraírta: érinthető ábra + postajelenet |
| S4-09 | Szintek, tévhitek, kvíz T13-T22 | content-author | DONE | 30 szint + 20 tévhit + 30+30 kvíz; T13–T22 → COMPLETE; gate OK; `check` zöld |
| S4-F1 | P03 Levélútvonalak (K11), P05 Csomagszámok (K02), P06 Rakodótér (K03), HU/EN; arany adatok P03-ra a prototípusból | puzzle-designer | DONE | puzzleGate 5×10k zöld; `check` zöld |
| S4-10 | Probe-képek, lefedettségi riport | gdx-engineer | DONE | list/hash/hash_en probe + README + coverage; sprintGate S4 PASSED |

Státuszok: TODO, IN_PROGRESS, DONE, BLOCKED (ok a megjegyzésben). A story-k a táblázat sorrendjében (függőségi sorrend) készülnek.

Megjegyzések:
- Sprint 2 és 3: minden story kész, review: `docs/sprints/S2-review.md`, `S3-review.md`; követelményeiket a kumulatív `sprintGate -Psprint=4` ellenőrzi. A specifikáció szerinti átnézés és a nyitott pontok: `docs/decisions/0032-spec-review-s1-s4.md`.
- S4 art: a `docs/art/gate-S4.md` FAIL; a `warehouse_w4`, `post_w1`, `post_w4` plate túl sötét, újra kell renderelni (külön folyamat). A gdx-nézetek a meglévő plate-ekkel + `rail_game` fallbackkal készülnek.
- A Sprint 1 lezárva: tag `sprint-1`, review: `docs/sprints/S1-review.md`.
