# Tanítási terv T01–T09 (S2) — összesítés oktatói jóváhagyásra

- Kör: Rendezőpályaudvar (T01–T09) · Sprint: 2 · Állapot: **Jóváhagyásra vár**
- Részletes lapok: `docs/review/T01.md` … `docs/review/T09.md` (ez a dokumentum az összefoglalás és a nyitott kérdések helye)
- Döntési bejegyzés: `docs/decisions/0018-teaching-plan-S2.md`
- Forrás: spec 3.2 (didaktikai elvek), 3.3 (lépcső és tudásszint), 3.10/5.6 (szakmai átvétel), 12. fejezet
  T01–T09 sorai, C. függelék; S2-10 (kvízbank, 27+27 kérdés), S2-11 (szintek, tévhitek; 0017),
  S2-14 (hibás modellek; 0014), S2-15/16/17 (generátor-esetek; 0012, 0015, 0016).

## 1. A 3.2 didaktikai elvek megvalósulása a T01–T09-en

| Elv (3.2) | Megvalósulás T01–T09-en | Bizonyíték |
|---|---|---|
| Kidolgozott példa, fokozatos visszavonás | Témánként 3 szint (L1: bevezető/tankönyvi bemenet; L2: véletlen közép; L3: kötelező eset); módok: Megfigyelés → Jóslás → Végrehajtás | `LevelCatalog` T01-L1…T09-L3; `SortingLevelsTest.threeLevelsPerTopicWithModesAndExecutableSteps` |
| Előrejelzés–megfigyelés–magyarázat | Minden döntési pont: Jóslás-kérdés → trace-lejátszás → invariánsra hivatkozó magyarázat | `Level.questions`, `Narration.feedbackArgs`; T03: 5+1 kérdés L1-en |
| Önmagyarázat | A „Miért?” a Jóslás magyarázata: a központi invariánsra hivatkozik (12. fejezet) | 9 lap 4. rovata; kvíz-`explanation` ≤ 220 karakter |
| Felidézéses gyakorlás | Ismétlés = feladat (végtelen generátorok), nem újraolvasás | `*GeneratorTest`: témánként 10 000 seed, megoldható, determinisztikus |
| Elosztott gyakorlás | Ütemező felejtési modellel (R(t), S × 2,2 / × 0,5; esedékes ha R < 0,85) | S2-18 (IN_PROGRESS); 3.5 képletei |
| Váltogatott gyakorlás | Végtelen műszak vegyes témákból (legfeljebb 2 egymás utáni azonos témából) | 3.4, 5.7 (tesztelt korlát) |
| Elsajátítás alapú haladás | Új téma csak az előfeltételek 3. szintje után — **kivéve a Q2 nyitott kérdést (T09/T15)** | 12. fejezet előfeltételek; lásd 3. rovat |
| Tévhit-alapú visszajelzés | 25 futtatható modell (3 EFF + 4 ASY + 4 kézi T03 + 14 Sorting); minden csali valódi hibás lépés | `EfficiencyModels`, `AsymptoticModels`, `InsertionBuggyModels`, `SortingBuggyModels`; **kivéve D1-et** |
| Kettős kódolás, jelzés | Fotorealisztikus jelenet + absztrakt nézet; kiemelés csak az aktív elemen | 9. fejezet; S2-25/26/27 (IN_PROGRESS) |
| Kívánatos nehézség | Célzott P = 0,75 (sáv 0,70–0,85); b-képlet számai nem hangoltak | 3.5; 0015/2, 0016/2,5; S2-18 szimuláció |

## 2. A 3.3 lépcső és tudásszint-feltételek témánként

Lépcső: Megfigyelés (0→1: végig lejátszva) → Jóslás (1→2: ≥ 80% helyes) → Kiegészítés → Végrehajtás
(2→3: hibátlanul a tankönyvi bemeneten) → Végtelen gyakorlás (3→4: képességküszöb + minden kötelező
eset) → Mesterpróba (4→5: + mesterszint-kritérium). n₀ témánként (a b-képlet horgonya; 0012, 0015, 0016):

| Téma | n₀ | 3. szint bemenete (tankönyvi) | 4. szint esetei (lefedve) | 5. szint (mesterszint) |
|---|---|---|---|---|
| T01 | 6 | `⟨5,2,4,6,1,3⟩` lépésszámlálással (T01-L1/L2) | BEST, WORST, AVERAGE | 3 egymás utáni pontos jóslat |
| T02 | 2 (pár) | rendezett pár-sablonok (T02-L1/L2) | LOG_BASE, NLOGN_VS_N1_01, SAME_CLASS_OTHER_FORM | ≥ 90% sorrend + 3 konstanspár |
| T03 | 6 | `⟨5,2,4,6,1,3⟩`, 12/9 (T03-L1) | EQUAL_KEYS, KEY_TO_FRONT (+3 kiegészítő) | 2 futás n ≥ 8-ra, egyik fordított |
| T04 | 8 | tankönyvi méret (T04-L1/L2 EXECUTE) | ODD_N, ONE_SIDE_EMPTY_EARLY, DUPLICATES | MERGE n = 8 + fa n = 11 |
| T05 | 10 | 6.2–6.4. ábra (T05-L1) | ONE_CHILD_NODE, MULTI_LEVEL_SIFT, EQUAL_KEYS | BUILD + 3 kivétel |
| T06 | 8 | 7.1. ábra (T06-L1) | ALL_LE_PIVOT, ALL_GT_PIVOT, EQUAL_TO_PIVOT (+SORTED_INPUT) | 3 PARTITION, köztük rendezett |
| T07 | 8 | 8.2. ábra (T07-L1) | ZERO_COUNT, EQUAL_KEYS_ORDER | B + stabilitás-kérdés |
| T08 | 7 | 8.3. ábra (T08-L1) | EQUAL_DIGIT_STABILITY | 2 futás d ≥ 3-ra |
| T09 | 10 | 8.4. ábra (T09-L1) | EMPTY_BUCKET, CROWDED_BUCKET | futás + eloszlás-kérdés |

## 3. Nyitott kérdések javaslattal

**Q1 — A 3. tudásszint T01/T02-re (nincs végrehajtható algoritmus).**
A 3.3 szerint a 3. szint feltétele „Végrehajtás hibátlanul a tankönyvi bemeneten”; T01-nek és T02-nek
nincs tömb-végrehajtása (GrowthRace-verseny, illetve ítélet-jegyzetek). Javaslat: T01/T02-re a 3. szint
feltétele „Jóslás ≥ 90% a tankönyvi versenyen/párokon + a 3 kvízkérdés helyes indoklással”; a 4. szint
feltétele változatlan (esetfedés + képességküszöb). A mesterszint-kritériumok (3 jóslat; ≥ 90% + 3
konstanspár) már most is mérés-alapúak, így a javaslat csak a lépcső megnevezését pontosítja.

**Q2 — A T09 T15-ös előfeltétele (T15 csak a 4. sprintben).**
A 12. fejezet T09-előfeltétele T03 + T15; T15 (Láncolt listák) az S4-ben készül, így a 3.2
elsajátítás-elv szó szerint véve T09-et S4-ig zárolná. Javaslat: S2-ben a T09 mechanikai előfeltétele
a T03 3. szintje (az edényeken belül beszúró rendezés fut — `BucketSort.insertionSort`, tehát a T09
végrehajtása ténylegesen T03-tudásra épít); a T15 formális előfeltételként S4-ben lép életbe, amikor a
láncolt-listás megvalósítás is taníthatóvá válik. A lapokon az előfeltétel „T03, T15 (T15: S4-től)” formában szerepel.

**Q3 — A Kiegészítés lépcsőfok hiánya.**
A 3.3 hatfokú lépcsőjének 3. foka (Kiegészítés: kész részlépések kiegészítése) a kódban nem létezik
(`Mode`: WATCH, PREDICT, EXECUTE, CHALLENGE; nincs Complete-mód). Javaslat: S2-ben a Jóslás fedi le a
2. szintet a mostani tartalommal; a Kiegészítés-mód S3-as story-ként kerüljön be (rész-trace
kiegészítése támaszként), és a 0018 utód-bejegyzése rögzítse a 2→3 átmenet új feltételét. A 9 lap
érvényessége e nélkül is fennáll (a szintek módjai dokumentáltak).

**Q4 — n₀ témánként.**
A 12. fejezet n-tartományt ad, n₀-t nem; az értékek a generátor-döntésekben vannak rögzítve
(`EfficiencyGenerator.N0 = 6`; 0012/1–2: T01 = 6, T02 = 2; `InsertionSortGenerator.N0 = 6`;
0015/1: T04 = 8, T05 = 10, T06 = 8; 0016/1: T07 = 8, T08 = 7, T09 = 10). Javaslat: a fenti 2. rovat
táblázata a jóváhagyással együtt kanonizálja az n₀-értékeket; későbbi változtatás csak új
döntési bejegyzéssel, az S2-18 adaptív horgonyával egyeztetve.

## 4. Talált eltérések (javítási tételek a SPRINT_STATUS megjegyzésébe)

- **D1 — T01/T02 generált-csali szövegek hiánya.** A 7 modell (`EFF_SHIFTS_ONLY`, `EFF_ALWAYS_WORST`,
  `EFF_OFF_BY_ONE`, `ASY_LOGBASE`, `ASY_CONSTFACTOR`, `ASY_NEAREXP`, `ASY_LOWERTERM`) `buggy.<ID>.title`
  és `buggy.<ID>.explain` kulcsai egyik nyelven sem léteznek (`misconceptions_{hu,en}.json`-ban nincs
  EFF_/ASY_ bejegyzés; `I18nBundleTest.generatedKeysExist` csak az Insertion/Sorting modelleket kéri).
  A 12. fejezet elve („minden rossz opció … saját tévhit-magyarázattal”) a T01/T02 végtelen feladataira
  nem teljesül; a formázó ilyenkor `[kulcs]` fejlesztői szöveget adna (`Msg.format`). Javítás: 7 tétel
  felvétele HU/EN szöveggel (content-author) + a kulcslét kapu-tesztbe emelése (algo-engineer).
- **D2 — T03-L1 EXECUTE-hiány.** A katalógusban T03-L1…L3 módjai WATCH+PREDICT; EXECUTE nincs, miközben
  a 3.3 szerint a 3. szint feltétele a tankönyvi bemenet hibátlan végrehajtása (T03-L1 éppen a tankönyvi
  bemenet). A core támogatja (`LevelSession`, `StepJudge`), a gdx-képernyő S2-02-ben készül. Javítás:
  T03-L1 EXECUTE felvétele a katalógusba (content-author, 1 soros változtatás + `SortingLevelsTest`-jellegű
  lefedés), vagy a 3. szint T03-ra vonatkozó értelmezésének rögzítése itt.
- **D3 — Reviewer-mezők „függőben”.** A kvízbank 27+27 és a tévhit-tár 21 tétele `reviewer: függőben /
  pending` jelöléssel áll (szerző: content-author). A 3.11 anyanyelvi átnézést kér nyelvenként.
  Javítás: átnézés + reviewer-kitöltés az aláírás előtt; ez az aláírás feltétele, nem a tartalom hibája.

## 5. Jóváhagyás

A 9 lap (`T01.md`…`T09.md`) egyenként tartalmaz „Eltérés / megjegyzés” és „Jóváhagyás” rovatot —
mindkettő üresen áll a felhasználó szaváig. A jóváhagyást csak a felhasználó adhatja meg (dátummal);
ennek rögzítése külön commit, az állapot ekkor „Állapot: Jóváhagyva (<dátum>)”.
