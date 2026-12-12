# Sprint-állapot

Aktuális sprint: 2 – "Rendezőpályaudvar: a teljes rendezés-fejezet, a Végrehajtás mód, a Növekedési verseny és a kvízbank"
Ág: sprint/2

| Story | Cím | Agent | Státusz | Megjegyzés |
|-------|-----|-------|---------|------------|
| S2-13 | Trace-mag bővítése: segédtömbök, edények, hívási keretek, általános szint | algo-engineer | DONE | |
| S2-25 | Mellékvágány-variáns (L, R, B): plate-ek, slot-sprite-ok | art-pipeline | IN_PROGRESS | hosszú render (≤ 11 h), leválasztott folyamat |
| S2-26 | Edény-variáns: plate-ek, sprite-ok | art-pipeline | IN_PROGRESS | hosszú render (≤ 8 h), leválasztott folyamat |
| S2-27 | Dioráma és Főmenü-renderek | art-pipeline | IN_PROGRESS | hosszú render (≤ 7 h), leválasztott folyamat |
| S2-28 | Menütéma | audio-designer | DONE | qa PASS, check zöld |
| S2-03 | Összefésülő rendezés, rekurziós fa adatai | algo-engineer | DONE | |
| S2-04 | Kupacrendezés: MAX-HEAPIFY, BUILD-MAX-HEAP, HEAPSORT | algo-engineer | DONE | |
| S2-05 | Gyorsrendezés: PARTITION, RANDOMIZED-QUICKSORT | algo-engineer | DONE | |
| S2-06 | Leszámláló, számjegyes és edényrendezés | algo-engineer | DONE | |
| S2-08 | Növekedési verseny core | algo-engineer | DONE | qa PASS (2. kör), 238 growth-teszt zöld |
| S2-01 | Végrehajtás mód a core-ban | algo-engineer | DONE | qa PASS, 3208 teszt zöld |
| S2-14 | Hibás modellek a rendezés-fejezethez (D2) | algo-engineer | DONE | qa PASS, 0014 döntés |
| S2-15 | Feladatgenerátorok T04–T06 | algo-engineer | DONE | qa PASS, 3x10k seed, T04 7.1s/T05 4.5s/T06 5.0s, fallback 0 |
| S2-16 | Feladatgenerátorok T07–T09 | algo-engineer | DONE | qa PASS, 3x10k seed, T07 11.1s/T08 10.0s/T09 6.1s |
| S2-17 | Feladatgenerátorok T01–T02 | algo-engineer | DONE | qa PASS, 10k seed zöld |
| S2-18 | Adaptív motor, Gyakorlópálya-session, adaptív szimuláció (D2) | algo-engineer | DONE | qa PASS, P 0.7455/0.7534/0.8185, θ-hiba ≤0.39 |
| S2-10 | Kvízmodell és kvízbank, T01/T02 szintszövegek | content-author | DONE | qa PASS, 27+27 kérdés |
| S2-11 | Szintek és tévhitek T04–T09 | content-author | DONE | qa PASS, 0017 döntés |
| S2-20 | Tanítási terv T01–T09 oktatói jóváhagyásra (D2) | content-author | DONE | Jóváhagyva (felhasználó, 2026-12-12). Követett megjegyzések: D1: 7 EFF/ASY buggy-kulcs szövege hiányzik → pótlás HU/EN + teszt; D3: kvíz+tévhit reviewer placeholderek → anyanyelvi átnézés. D2 megoldva (T03 EXECUTE kész, S2-02). |
| S2-F1 | Feladatműhely-keret (core codeworld.puzzle), sablonok, puzzleGate | puzzle-designer | DONE | qa PASS, 29 teszt zöld |
| S2-F2 | P01 Vágányfoglalás (K04), HU/EN, arany adatok | puzzle-designer | DONE | qa PASS, puzzleGate 1 puzzle |
| S2-21 | Web: Wasm GC build, funkciódetektálás (P2) | platform-engineer | DONE | check zöld; webDist js+wasm egy index.html-lel; 0019-web-wasm-gc döntés, méretek: js 5.3MB wasm 4.5MB |
| S2-22 | Android: immerzív mód, insets, haptika (P2) | platform-engineer | DONE | check zöld; bundleRelease zöld; 0019-android döntés; emulátor nincs, review jelzi |
| S2-23 | Zenemotor asztalon és weben, MP3-kalibráció (P2) | platform-engineer | DONE | check zöld; audioProvenance OK; 0019-music döntés; Chrome 0 / Firefox 576 minta eltolás |
| S2-24 | Android zenemotor: AudioTrackMusicEngine (P2) | platform-engineer | DONE | check zöld; bundleRelease zöld; 0020 döntés; eszköz nincs, review jelzi |
| S2-07 | Fa- és rekurziónézet, segédtömbök és edények | gdx-engineer | DONE | check zöld; heap-view + merge-view kapu zöld; variáns-plate fallback (S2-25/26 renderel), 0021 döntés |
| S2-02 | Végrehajtás interakciók a képernyőn | gdx-engineer | DONE | check zöld; level-execute + 7 re-verified probe zöld; 0022 döntés |
| S2-09 | Növekedési verseny képernyő | gdx-engineer | DONE | check zöld; growth-race/order/claims/t01 probe-kapu zöld; 0023 döntés |
| S2-19 | Gyakorlópálya képernyő | gdx-engineer | DONE | check zöld; practice-yard probe-kapu zöld; 0024 döntés |
| S2-31 | Feladatműhely képernyő (S21), Saját kód | gdx-engineer | DONE | check zöld; workshop-plan HU+EN probe-kapu zöld; 0025 döntés |
| S2-29 | Főmenü és szektortérkép az új renderekkel, menütéma | gdx-engineer | DONE | check zöld; menu/sector-map/settings probe-kapu zöld; 0026 döntés |
| S2-30 | Sprint 2 kapu: COMPLETE-bizonyíték, terv-jóváhagyás, szimuláció | build-engineer | DONE | kapu zöld a tanítási terv jóváhagyásáig (megadva: kapu OK S2); SeededRandom a webes buildhez; 0027 döntés |
| S2-12 | Probe-képek, lefedettségi riport | gdx-engineer | DONE | 8 S2-kép + 11 S1-kép újragenerálva, kapuval; gate-S2.md; README; coverage COMPLETE; 0027 döntés |

Státuszok: TODO, IN_PROGRESS, DONE, BLOCKED (ok a megjegyzésben). A story-k a táblázat sorrendjében (függőségi sorrend) készülnek.

A Sprint 1 lezárva: tag `sprint-1`, review: `docs/sprints/S1-review.md`.
