# 0015 – Feladatgenerátorok T04–T06: n₀, döntéstípus, csali-szabály, kizárások (S2-15)

Dátum: 2026-12-12 · Story: S2-15 (algo-engineer) · Állapot: elfogadva (implementálva)

## Kontextus

A T04–T06 generátorok (`MergeSortGenerator`, `HeapSortGenerator`, `QuickSortGenerator`) az
S2-16-tal közös mintát követik (spec 4.7: bemenet → referencia → esetfedés → csalik →
egyértelműség → nehézség; legfeljebb 50 újrasorsolás + kézzel ellenőrzött tartalékbank;
tankönyvi bemenet kizárva; `TaskGenerator`/`Task`/`Difficulty`/`CaseId`/`Choice` API). Ez a
bejegyzés a T04–T06-ra vonatkozó döntéseket rögzíti; a T07–T09 megfelelőit az S2-16 saját
bejegyzése (0016) tartalmazza. Ahol a 0016 „közösnek" nevez egy konvenciót, ott az eltérést
külön pont rögzíti (6. és 7. pont).

## Döntések

| # | Döntés | Indoklás |
|---|---|---|
| 1 | n₀: T04 = 8, T05 = 10, T06 = 8 | A 12. fejezet T04–T06 sora n-tartományt ad, n₀-t nem; a 0008/4 logika szerint a tankönyvi bemenet mérete (a story előírja; S2-18 horgonya). |
| 2 | `DecisionType.COMPARE_SHIFT_SWAP` mindhárom generátor b-számításához | A kérdések `NEXT_STEP` lépésválasztások (másolat, csere, regiszterírás, híváskeret) és `MERGE_SOURCE` vágányválasztások (összehasonlítás eredménye) — a 3.5 „összehasonlítás, eltolás, csere 0" sora; a minta (`InsertionSortGenerator`) ugyanezt használja. Képlet: `AdaptiveModel.difficulty(ENDLESS_PRACTICE, COMPARE_SHIFT_SWAP, n, n₀, !must.isEmpty())`. |
| 3 | Tankönyvi kizárás: T04 `{5, 2, 4, 7, 1, 3, 2, 6}` (CLRS 2.4. ábra), T05 `{16, 14, 10, 8, 7, 9, 3, 2, 4, 1}` (CLRS 6.4(a) ábra), T06 `{2, 8, 7, 1, 3, 5, 6, 4}` (CLRS 7.1. ábra) | A 4.7 szerint az arany bemenet a generált sorban nem jelenik meg; mindhárom a hivatkozott CLRS-példa teljes bemenete, pontosan n₀ mérettel. Az S2-11 L1-szintjei ugyanezeket a tömböket kapják (ha az S2-11 a T04-hez a 2.3. ábra résztömbjét választja, a `TEXTBOOK`-ot frissíteni kell). |
| 4 | T04: `NEXT_STEP` + `MERGE_SOURCE` kérdések; a `MERGE_TIE_RIGHT` csali vágányválasz | A döntetlen-másolat utóállapota azonos értékkel azonos (0014/4): `NEXT_STEP`-csalinak alkalmatlan. Ezért a T04-feladat ≥ 1 `NEXT_STEP`-kérdést (`MERGE_NOSENTINEL` `Alloc`-csalival, utóállapotban különböző) és ≥ 1 `MERGE_SOURCE`-kérdést kap (döntetlen-összehasonlításnál a helyes L-másolat és a `MERGE_TIE_RIGHT` valódi R-másolata ugyanarra az A-pozícióra; a vágányok különböznek). A `MERGE_SOURCE`-döntések is választás-index szemantikájúak (`correctAnswer` az opció indexe), mint a mintában. |
| 5 | Esetdefiníciók (kényszerítés és fedés ezeken értett) | T04: `ODD_N` (páratlan n — a méret a `Difficulty`-ből jön, kényszerre ±1), `ONE_SIDE_EMPTY_EARLY` (van olyan MERGE, ahol az egyik vágány kiürülésekor még ≥ 2 pozíció hátravan; rendezett bemenetre a felső összefésülés garantálja), `DUPLICATES` (azonos pár; a sorsolás mindig páros indexű szomszédos duplikátumot tesz be, így a levél-összefésülés döntetlent hasonlít). T05: `ONE_CHILD_NODE` (van `MAX-HEAPIFY`-hívás BUILD-keretben egyetlen gyerekkel — páros n-re az első BUILD-hívás ilyen), `MULTI_LEVEL_SIFT` (egymásba ágyazott `MAX-HEAPIFY`-mélység ≥ 2; felszálló bemenetre garantált), `EQUAL_KEYS` (duplikátum). T06: a felső `PARTITION` tulajdonságai (pivot = utolsó elem): `ALL_LE_PIVOT` / `ALL_GT_PIVOT` / `EQUAL_TO_PIVOT`, plusz `SORTED_INPUT` (nem szigorúan növő). |
| 6 | Csoportosítás: első lépés-eltérés + utóállapot-szűrő (nem első állapot-eltérés) | A story a `SortingBuggyModels.forTopic` + `firstDifference` párosra épít, a minta ugyanezt teszi. T04–T06-ra egyenértékű a 0016/4 szabállyal: minden felhasznált modell első lépés-eltérése állapotváltoztató (`Alloc`, `Call`/`Return`, `SetRegister`, eltérő értékű `Swap`), egyedül a `MERGE_TIE_RIGHT`-másolat állapot-semleges — azt a 4. pont szerinti vágánycsali fedi (állapot-eltérése −1, azaz soha). Kivétel-kombinációk (pl. T06 `ALL_GT` + `EQUAL`) a tartalékbank után is `IllegalStateException`-t adnak (mint a T03 `REVERSED` + `ELEMENT_STAYS`). |
| 7 | `Difficulty.valueRange` jelentése | T04: értékek 1‥max(n, min(99, valueRange)) közül különbözően + 1 kényszer-duplikátum (a stabilitás-csalihoz döntetlen kell). T05: 1‥min(valueRange, n)-ből visszatevéssel (duplikátum gyakori). T06: családok (rendezett / fordított / 1‥3 klaszterezett / 1‥max(n, min(99, valueRange)) szórt) negyed-negyed arányban; kényszerre célzott átrendezés (max/min az utolsó helyre, `a[0] = pivot`). A b-képlet így T04–T06-ra `COMPARE_SHIFT_SWAP`-pal számol, míg a 0016 a T07–T09 pozíció-kérdéseire `INDEX_ADDRESS`-t használ — nem konfliktus, hanem más kérdéstípus (egyeztetendő az S2-18-cal, ha egységesíteni akarja). |
| 8 | Tartalékbank (4–4 kézzel ellenőrzött bemenet, mindegyikre ≥ 2 csali) | T04: `{5,2,4,6,1,3,4,2}`, `{4,1,2,2,5,3,6}`, `{1,2,3,3,4,5,6,7}`, `{9,8,7,6,5,4,4,3,2}`. T05: `{5,2,4,6,1,3,9,8}`, `{1,2,3,4,4,5,6,7,8,9}`, `{9,8,7,6,5,4,3}`, `{3,1,4,1,5,9,2,6,5}`. T06: `{3,6,1,4,6,5,9,2,6}`, `{1,2,3,4,5,6,7,8}`, `{8,7,6,5,4,3,2,1}`, `{5,2,4,6,1,3,5}`. Használat: példányszintű számláló (`fallbackUses()`), a teszt 10 000 seeden 0-t vár és naplózza. |

## Érvényesítés

`MergeSortGeneratorTest`, `HeapSortGeneratorTest`, `QuickSortGeneratorTest`: témánként 10 000
seed (megoldható, pontosan egy helyes, minden csali valódi hibás lépés ugyanazon a bemeneten,
T04-ben fajtánként: `NEXT_STEP`-re páronként különböző utóállapotok, `MERGE_SOURCE`-ra
páronként különböző vágányok; ≥ 2 diagnosztikus csali, ebből T04-ben mindkét fajtából ≥ 1;
determinizmus, tankönyvi kizárva; tartalékhasználat 0); esetenként 200 seed kényszerítés
(`mustCover`, b a 2. pont képletével); 1 000 véletlen seedből minden eset ≥ 3% (T04
`Difficulty(6 + seed % 11, …)`, T05 `Difficulty(7 + seed % 9, …)`, T06 `Difficulty(7 + seed % 6, …)`
méret-váltogatással). Mért futásidő (10 000 seed): T04 ≈ 16 s, T05 ≈ 11 s, T06 ≈ 10 s.
