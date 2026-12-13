# Sprint 4 – review: „Raktárváros és Postahivatal: alapvető adatszerkezetek és a teljes hasítás-fejezet"

Állapot: kód, tartalom és render kész (2026-12-13); `sprintGate -Psprint=4` zöld (SPRINT GATE PASSED: S4).
Utólagos review és beépítés ugyanaznap: lásd „A beépítés során javítva” és a 0031 döntést.

## Mi készült el

- **Dinamikus halmaz, verem/sor, lista** (S4-01, S4-02, S4-03): `DynamicSet`/`Operation` kártya-keret
  (`SortedArraySet`), `ArrayStack`/`ArrayQueue` (körkörös fej/vég, OVERFLOW/UNDERFLOW állapotlépés),
  őrszemes kétirányú `SentinelList` (LIST-SEARCH/INSERT/DELETE, mutatónkénti régi/új érték);
  generátorok T13–T15 (10k seed, 0 fallback).
- **Tömbös objektumok, gyökeres fák** (S4-04, S4-05): `ArrayObjects` (több- és egytömbös,
  ALLOCATE/FREE-OBJECT, OUT_OF_STORAGE állapotlépésként), `LeftChildRightSibling` (fokszámos fa →
  bal-gyerek/jobb-testvér, csúcsonkénti ENCODE-lépések); generátorok T16–T17 (10k seed, 0 fallback).
  Döntés: 0029 (T17 fokszám: belső csúcs 1–5, levél 0 gyerekkel).
- **Hasítás-fejezet** (S4-06): `DirectTable`, `ChainedTable` (α-számítás), `DivisionHash` +
  `MultiplicationHash` (m = 2^p csapda elutasítva, felső p bit), `LinearProbing` + `QuadraticProbing`
  (körbefordulás, elsődleges csomósodás), `DoubleHashing` (h₂ relatív prím); közös `HashGenerator`
  T18–T22-re (10k seed/téma, 0 fallback).
- **Nézetek** (S4-07, S4-08): `StructureView` – minden struktúra tankönyvi ábrája a mögötte álló
  memóriacellákkal, érinthető cellákkal; `StructureScene` – a raktár (ládák, őrszem, mutatókábelek) és a
  postahivatal (levelek, láncok, sorszámozott kipróbálás) renderelt jelenete. A `V` gomb vált köztük.
- **Tartalom** (S4-09): T13–T22 × L1–L3 (30 szint; T18/T20 csak WATCH+PREDICT, 0027-minta),
  24 futtatható tévhit-modell, 30+30 kvízkérdés arany-számítással; T13–T22 → COMPLETE
  (T18/T20 `executeLevelIds=[]` jelzéssel). Döntés: 0030 (tartalom-konvenciók).
- **Feladatműhely** (S4-F1): P03 Levélútvonalak (K11, arany adatok a `gen_sorters` prototípusból:
  46610915752 / 3065283702), P05 Csomagszámok (K02), P06 Rakodótér (K03); `puzzleGate` 5×10k zöld.
- **Kapuk** (S4-10): `list-view`, `hash-view`, `hash-view_en` probe-képek (S4-09 utáni újragenerálás
  valódi címekkel), `curriculum-coverage.md` (T01–T22 COMPLETE), README (Raktárváros, Postahivatal).

## A beépítés során javítva

- Végrehajtás és Kihívás: a T13–T22 (és a T10) pályái kézzel nem voltak befejezhetők; most minden lépés
  érintéssel is elvégezhető, NIL gombbal. A régebbi pályákon: T06 önmagával vett cseréje, T09 edényeinek
  fordított koppintása, T09-L3 nem látszó 11–12. edénye, hiányzó megerősítő gomb.
- 39 eljárás valódi, soronként követett pszeudokódja, magyarul és angolul; új narráció és tippek.
- Jóslás kérdésekkel a T14–T17 és T20 témákon; valódi választás a T10 és T13–T22 Gyakorlásában.
- A T01/T02/T18/T20 témákra épülő Gyakorlás feloldható lett; az esetnevek lefordítva.
- Hibás állítások javítva három tévhit- és hét kvízszövegben (részletek: 0031).

## A specifikáció szerinti átnézés során pótolva (0032)

Kvíz (S12), Ma (S18), Végtelen műszak (S17), Heti kihívás, Téma részletei (S20), mentési kód, webes offline mód,
Folytatás a főmenüben, szektoronkénti fényállapot. A gépi végigjátszás ezeket is bejárja.

## Nyitott pontok lezárása (0033)

Kiegészítés lépcsőfok, a 2–4. szektor teljes hangkészlete, szóló ambiens és tárgyhangok, előhívott sötét háttérképek,
telefonos nagyító, QR-kód a mentéshez, Feladatműhely-lista, kisebb webes első letöltés.

## Mérőszámok

| | |
|---|---|
| Tesztek | core 20 444, gdx 202, web 207 – mind zöld (köztük 10k-seedes generátortesztek minden témára) |
| `core` lefedettség (JaCoCo) | sor ≥ 90 %, ág ≥ 80 % (`check` része, zöld) |
| Probe-képek | `docs/visual/sprint-4/`: `list-view`, `hash-view`, `hash-view_en`; kontraszt ≥ 4,5 : 1, nyújtás ≤ 2,0× |
| Tananyag-lefedettség | `docs/curriculum-coverage.md`: T01–T22 COMPLETE (COMPLETE: 22, ENGINE: 0, NONE: 25) |
| Feladatműhely | `puzzleGate`: 5 feladat × 10 000 seed zöld |
| Sprint-kapu | `sprintGate -Psprint=4`: SPRINT GATE PASSED: S4 (skip kapcsolók nélkül) |

## Ismert korlátok

- A 2. és 3. sprintnek külön kapufutása nem volt; követelményeiket a kumulatív `sprintGate -Psprint=4` ellenőrzi.
- A specifikációhoz képest nyitott pontok listája: 0033.
- T20 pályánként egyetlen számítást mutat; több kulcs összevetése (miért csapda a kettőhatvány) még hiányzik.
- T18-L1 64 rekesze nem fér el a postai falon, ezért ott csak az ábra látszik.
- D3, az anyanyelvi átnézés (kvíz és tévhitek) továbbra is nyitott (S2-review óta).
- Eszköz (Android-készülék) továbbra sincs: az új nézetek készülék-tesztje elmaradt.
