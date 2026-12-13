# 0016 – Feladatgenerátorok T07–T09: n₀, csali-szabály, kizárások (S2-16)

Dátum: 2026-12-12 · Story: S2-16 (algo-engineer) · Állapot: elfogadva (implementálva)

## Kontextus

A T07–T09 generátorok (`CountingSortGenerator`, `RadixSortGenerator`, `BucketSortGenerator`)
az S2-15-tel közös mintát követik (spec 4.7, legfeljebb 50 újrasorsolás + kézzel ellenőrzött
tartalékbank, tankönyvi bemenet kizárva). Ez a bejegyzés a T07–T09-re vonatkozó döntéseket
rögzíti; a T04–T06 megfelelőit az S2-15 saját bejegyzése tartalmazza. A közös konvenciók
(4. és 5. pont) a két story között egyeztetve vannak.

## Döntések

| # | Döntés | Indoklás |
|---|---|---|
| 1 | n₀: T07 = 8, T08 = 7, T09 = 10 | A 12. fejezet T07–T09 sora n-tartományt ad, n₀-t nem; a 0012/1 logika szerint a tankönyvihez közeli, könnyű képviselő: T07-nél a tartomány alja, T08-nál a közepe, T09-nél a kerek középérték (a b-képlet horgonya, nem generált méret). |
| 2 | `DecisionType.INDEX_ADDRESS` mindhárom generátor b-számításához | A kérdések (`COUNT_POSITION`, `RADIX_POSITION`, `BUCKET_INDEX`-helyzetű `NEXT_STEP`) index-/cím-döntések, nem összehasonlítás/lépés-számlálás; az `INDEX_ADDRESS` +0,3 eltolása a 3.5 szerinti besorolásuk. |
| 3 | T09-ben n = 10 nem generálódik (8, 9, 11, 12 jön; kért 10-est a sorsolás 9-re vagy 11-re képez) | n = 10-nél `Hundredths.bucket(10, k)` = `k / 10`, azaz a `BUCKET_FIXEDINDEX` modell (`⌊10·A[i]⌋`, 10 edény) trace-e azonos a referenciával: nem ad csalit (0014/7 is rögzíti). |
| 4 | Közös csali-szabály (S2-15-tel közös): a döntési pont az első **állapot-eltérésnél** van, nem az első lépés-eltérésnél | A 4.7 4. lépése („az első eltérő lépésnél döntési pont”) és 5. lépése (az opciók utóállapotai páronként különböznek) olvasás-lépéseknél ütközik: `COUNT_FORWARD` / `RADIX_UNSTABLE` első eltérése egy állapotot nem változtató `Read`, két `Read`-opció utóállapota azonos lenne. Ezért a csoportosítás alapja `firstStateDivergence`: az első index, ahol a referencia előállapoton a hibás lépés más utóállapotra vezet, mint a referencia-lépés. A csali ettől függetlenül valódi hibás lépés (ugyanazon input, ugyanazon index). |
| 5 | Közös b-képlet (S2-15-tel közös): `AdaptiveModel.difficulty(ENDLESS_PRACTICE, INDEX_ADDRESS, n, n₀, !must.isEmpty())` | A 3.5 zárt képlete; a számok nem hangoltak. T07/T08/T09-re az `INDEX_ADDRESS` a 2. pont szerint. |
| 6 | Tankönyvi kizárás: T07 `{2, 5, 3, 0, 2, 3, 0, 3}` (8.2. ábra), T08 `{329, 457, 657, 839, 436, 720, 355}` (8.3. ábra), T09 `{78, 17, 39, 26, 72, 94, 21, 12, 23, 68}` (8.4. ábra) | A 4.7 szerint az arany bemenet a generált sorban nem jelenik meg; az S2-06 tesztek `FIGURE_8_*` konstansai. |
| 7 | `Difficulty.valueRange` jelentése: T07-nél k (3–9-re vágva), T08-nál a jegyszám d (2–4-re vágva), T09-nél figyelmen kívül hagyva | T09-ben nincs érték-skálaparaméter (a kulcsok mindig századok 0‥99-ből); a nehézségi tengely a csomósodás: `mustCover` nélkül a sorsolás fele-fele egyenletes/csontosodó eloszlást ad, `CROWDED_BUCKET` kényszerre mindig csomósodót. |
| 8 | T07 `ZERO_COUNT` a 0‥max tartományon értett (C mérete max+1) | A referencia `CountingSort()` k = maxszal fut, így a C[i] = 0 eset pontosan a 0‥max-beli hiányzó érték. |
| 9 | Palindrom T07/T08 bemenet nincs (a sorsolás a végeket különbözővé teszi) | Palindromra a `COUNT_FORWARD` / `RADIX_UNSTABLE` trace-e állapotról állapotra azonos a referenciával (tükrözött bejárás, felcserélhetetlen értékek), így nem adna csalit; a javítás multiset-tartó csere, ezért az esetfedést nem sérti. |

## Érvényesítés

`CountingSortGeneratorTest`, `RadixSortGeneratorTest`, `BucketSortGeneratorTest`: témánként
10 000 seed (megoldható, pontosan egy helyes, minden csali valódi hibás lépés az azonos indexen,
`firstDifference ≤ döntési index`, különböző utóállapotok, ≥ 2 diagnosztikus csali, determinizmus,
tankönyvi kizárva); esetenként 200 seed kényszerítés; 1 000 véletlen seedből minden eset ≥ 3%;
T09 csomósodó bemenet is [0, 1)-ben marad (1000 seed).
