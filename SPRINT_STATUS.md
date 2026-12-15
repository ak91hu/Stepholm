# Sprint-állapot

Aktuális sprint: 5 – „Erdő: bináris keresőfák, piros-fekete fák, augmentált fák"
Ág: sprint/5 (a main-ről ágazva, sprint-4 merge után)

| Story | Cím | Agent | Státusz | Megjegyzés |
|-------|-----|-------|---------|------------|
| S5-01 | BST: bejárások, keresés, min/max, megelőző/rákövetkező | algo-engineer | DONE | T23–T25 → ENGINE; `check` zöld |
| S5-02 | BST beszúrás és törlés (rákövetkező kulcsának átmásolása) | algo-engineer | DONE | T26 → ENGINE; `check` zöld |
| S5-03 | Forgatások, RB-INSERT, RB-INSERT-FIXUP | algo-engineer | DONE | T27–T28 → ENGINE; `check` zöld |
| S5-04 | Rendezett-minta-fa: size mező, OS-SELECT, OS-RANK | algo-engineer | DONE | T29 → ENGINE; `check` zöld |
| S5-05 | Intervallum-fa: max mező, INTERVAL-SEARCH | algo-engineer | DONE | T30 → ENGINE; `check` zöld |
| S5-06 | Fa-renderelő: automatikus elrendezés, forgatás-animáció | gdx-engineer | DONE | tree-view probe + kontraszt/stretch zöld; `check` zöld |
| S5-07 | Erdő-képernyő, Végrehajtás interakciók | gdx-engineer | DONE | tree-execute probe + kontraszt/stretch zöld; `check` zöld |
| S5-08 | Szintek, tévhitek, kvíz T23–T30 | content-author | DONE | 24 szint + 16 tévhit + 24+24 kvíz; T23–T30 → COMPLETE; `check` zöld |
| S5-F1 | P10 Magszóródás (K06), P11 Rakománypakolás (K12), HU/EN | puzzle-designer | DONE | puzzleGate 7×10k zöld; `check` zöld |
| S5-09 | Probe-képek, lefedettségi riport | gdx-engineer | DONE | tree/tree_en/rb-rotate/tree-execute + README + coverage; sprintGate S5 PASSED |

Előző sprint (4 – lezárva, merge-ölve `main`-re, tag `sprint-4`):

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
- Sprint 2 és 3: minden story kész, review: `docs/sprints/S2-review.md`, `S3-review.md`; követelményeiket a kumulatív `sprintGate -Psprint=4` ellenőrzi. A specifikáció szerinti átnézés és a nyitott pontok: `docs/decisions/0032-spec-review-s1-s4.md`, `0033-open-points-s1-s4.md`.
- Lezárt sprintek: Sprint 1 (tag `sprint-1`, review: `docs/sprints/S1-review.md`), Sprint 4 (tag `sprint-4`, review: `docs/sprints/S4-review.md`), Sprint 5 (tag `sprint-5`, review: `docs/sprints/S5-review.md`).
