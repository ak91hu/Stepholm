# 0034 - S5-08 tartalmi konvenciók T23-T30: végrehajtható erdő, döntés nélküli PREDICT, tükrözött/lapos tévhitek

- Állapot: Jóváhagyva (implementáció kész)
- Story: S5-08; spec 2. (PLAYABLE/COMPLETE), 3.11, 12. fejezet T23–T30 sorai, C. függelék

## Döntés

1. Mind a nyolc erdő-téma végrehajtható: a 0027 „nincs végrehajtható algoritmus" jelzés
   egyikre sem áll (T18/T20-minta nem kell). Indoklás: még az olvasó bejárások és
   lekérdezések is a játékos által végzett mutató-írásokkal építik fel az alakot (a
   `BINARY-SEARCH-TREE` futás link-beállítása), ezért az `Evidence.executeLevelIds`
   mindenhol a három katalógusbeli EXECUTE-szint.
2. Az erdei trace-ek nem tartalmaznak döntési pontot (a `codeworld.algo.tree`
   csomagban nincs `rec.decision` hívás), ezért a T23–T30 szintek PREDICT-módja a
   0030/4 mintára kérdés nélkül pereg le. A tévhitek ezeken a témákon a
   VÉGREHAJTÁS-bírálatban (`StepJudge.judgeExecute` modell-hozzárendelés) és a
   kvízbankban jelennek meg; kézzel írt rossz opció sehol sincs.
3. CHALLENGE az S3-03 szabály kiterjesztésével mind a nyolc témán (T23–T30):
   mindegyik műveletsor-visszajátszás (bejárás- és műveletkártyák), ezért a tankönyvi
   keret (1,0-s szorzó) mindenhol pontosan illeszkedik.
4. Az új hamis-modellek nem a teljes műveletet játsszák újra, hanem a referencia
   futásának megnyitását (külső keret + tömbfoglalások) másolják, majd minden
   link-cellát sérülten írnak: a tükrözött változat a bal/jobb linket cseréli, a lapos
   változat minden szülőt a gyökérre mutat. A futó a közös `TreeCorrupt` segéd
   (`codeworld.learn`); mindkét sérülés legkésőbb a harmadik csúcsnál eltér (a gyökérnek
   legfeljebb két gyereke lehet), ezért az 1000 seeden mért 90%-os küszöb tartalékkal
   teljesül. Új hamis-modell azonosítók: BST_MIRRORED/FLAT, BST_SEARCH_MIRROR/FLAT,
   BST_SUCCESSOR_MIRROR/FLAT, BST_EDIT_MIRRORED/FLAT, ROTATE_MIRRORED/FLAT,
   RB_INSERT_MIRRORED/FLAT, OS_SELECT_MIRRORED/FLAT, INTERVAL_MIRRORED/FLAT
   (pszeudokód-sorszámok a `BuggyDecoys.LINES` táblában: egységesen {1, 1}).
5. `Narration`: a `Mark(EXAMINED)` lépésre új `narr.visit` kulcs (a `PLACED` fajta
   továbbra is `narr.start`, a `LevelCatalogTest` rögzíti); a keretezett erdei
   művelet-összegzések a meglévő `narr.card` kulcsot használják, a forgatásokra és a
   javító-iterációkra új `narr.rotate`/`narr.fixup`, a leereszkedési döntésekre új
   `narr.searchStep` kulcs jött.
6. `CodeTrack`: az 5 új külső eljárás egy-soros pszeudokóddal szerepel
   (`BINARY-SEARCH-TREE`, `BST-INSERT-DELETE`, `RED-BLACK-TREE`,
   `ORDER-STATISTIC-TREE`, `INTERVAL-TREE`).

## Következmény

- `Level.predictModels` a T23–T30 modelleket adja vissza; az `AlgorithmRegistry`
   mind az 5 új eljárást sérült-linkű decoy-hátterű választóval regisztrálja
   (a fák döntéspont nélkül futnak, ezért a választó sosem kérdez).
- Kvízbank: 66-ról 90-re nőtt (témánként 3 új kérdés, T23–T30 × Q1–Q3, HU + EN).
- Tévhit-tételek: 56-ról 72-re nőtt (16 új `buggy.*` magyarázat); kártya-szám 52-ről
  68-ra nőtt (minden magyarázat formázható a hivatkozott sorszámokkal).
- `GateCheck`: T23–T30 a katalógus EXECUTE-szintjeivel egyezik; a `CoverageRegistry`
  mind a nyolc témán COMPLETE teljes evidence-szel (motor-teszt, `ForestBuggyModelsTest`,
  `LevelCatalogTest`, `TreeLevelsTest`, generátor-teszt; szintek L1–L3; EXECUTE L1–L3).
