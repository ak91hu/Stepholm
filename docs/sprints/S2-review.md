# Sprint 2 – review: „Rendezőpályaudvar: a teljes rendezés-fejezet, a Végrehajtás mód, a Növekedési verseny és a kvízbank”

Állapot: kód és render kész (2026-12-13); a `main`-be olvasztás és a `sprint-2` tag még hátravan.

## Mi készült el

Az S2-25/26/27 renderek elkészültek (`docs/art/gate-S2.md`: PASS), és a 2026-12-13-i review során kerültek be ténylegesen a
játékba; a review súlyos hibáit és a javításokat a 0028-as döntés írja le.

- **Rendezés-fejezet, mag** (S2-13, S2-03…S2-06, S2-01): trace-bővítés, összefésülő-,
  kupac-, gyors-, leszámláló-, számjegyes- és edényrendezés, Végrehajtás mód a core-ban.
- **Tanítás** (S2-14…S2-18): hibás modellek, generátorok T01–T09 (3×10k seed),
  adaptív motor Gyakorlópálya-sessionnel; a 60 napos szimuláció a 0,70–0,85 sávban.
- **Tartalom** (S2-10, S2-11, S2-20): kvízmodell és kvízbank (témánként 3+3 kérdés),
  szintek és tévhitek T04–T09, jóváhagyott tanítási terv (0018, felhasználó).
- **Feladatműhely** (S2-F1, S2-F2, S2-31): P01 Vágányfoglalás arany adatokkal,
  Pólya-képernyő példa-seeddel (34 → 6/5/14), Saját kód letöltéssel mindhárom platformon.
- **Platformok** (S2-21…S2-24): Wasm GC + JS-fallback egy index.html-lel, immerzív
  Android haptikával, zenemotor asztalon/weben/Androidon MP3-kalibrációval.
- **Képernyők** (S2-07, S2-02, S2-09, S2-19, S2-29): fa- és rekurziónézet, Végrehajtás-
  interakciók, Növekedési verseny Labor, Gyakorlópálya, új főmenü (30 s fényváltás)
  és dioráma-szektortérkép (horgony-címkék, 0,8 s búra-emelkedés).
- **Kapuk** (S2-30, S2-12): COMPLETE-bizonyíték (EXECUTE-kölcsönösség, kvízszám,
  generátor, jóváhagyott terv, szimulációs sáv), `SeededRandom` (bitegyező SplitMix
  a TeaVM-hiányzó `SplittableRandom` helyett, tartalomváltozás nélkül), 8 S2 + 11 S1
  probe-kép kapuval, T01–T09 = COMPLETE riport.

## Mérőszámok

| | |
|---|---|
| Tesztek | core 10891, gdx 145 – mind zöld (köztük 10k-seedes generátortesztek, 15 SeededRandom-eset) |
| `core` lefedettség (JaCoCo) | küszöb sor 90 % / ág 80 % (`check` része, zöld) |
| Játékba építési kapu | `docs/art/gate-S2.md`: menü/dioráma/búrák PASS (render-metrika az art-folyamatnál) |
| Probe-képek | `docs/visual/sprint-2/` 8 kép (köztük `level-execute_en`), `docs/visual/sprint-1/` 11 kép újragenerálva; minden futam ≥ 4,5 : 1, nyújtás ≤ 2,0× |
| Tananyag-lefedettség | `docs/curriculum-coverage.md`: T01–T09 COMPLETE |
| Sprint-kapu | `curriculumGate -Psprint=2` OK; a teljes `sprintGate` az art-leállás utáni webDist-re vár |

## Ismert korlátok

- A Wasm GC build a TeaVM 0.15.0 hibája miatt az első képkockákban összeomlik; az alapértelmezett backend a JavaScript (0019).
- A webes változat induláskor minden assetet letölt (kb. 180 MB, 3400 kérés); szektoronkénti csomagolás kell.
- Az S2-21…S2-24 storykhoz nincs feljegyzett független `qa-reviewer` ellenőrzés; a webes részt a 2026-12-13-i böngészős
  végigjátszás ellenőrizte, az androidosat valódi készüléken még senki.
- Eszköz (Android-készülék) továbbra sincs: az AudioTrack-motor és az immerzív mód
  review-ban jelölve (0020, 0019-android).
- A kompakt fülléc 5 füllel középen töri a címkéket (olvasható, kapu-zöld); a végleges
  rövid címkék a 3. sprint UI-munkája lehetnek.
- D1 (7 EFF/ASY tévhit-szöveg) pótolva; D3, az anyanyelvi átnézés (kvíz és tévhitek) nyitott.
- `SeededRandom` tudatosan nem a JDK-osztály: ha a TeaVM osztálykönyvtára később
  tartalmazza a `SplittableRandom`-ot, a differenciális teszt mellett is marad (spec 4.4
  az adatfolyam-egyezést írja elő, nem az osztálynevet).
