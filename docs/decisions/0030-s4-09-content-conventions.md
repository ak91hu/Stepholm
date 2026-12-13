# 0030 – S4-09 tartalmi konvenciók T13–T22: nincs-végrehajtható jelzés, INSERT-dekoy, kihívás

- Állapot: Jóváhagyva; a 4. pontot és a `CodeTrack`-következményt a 0031 felülírja
- Story: S4-09; spec 2. (PLAYABLE/COMPLETE), 3.11, 12. fejezet T13–T22 sorai, C. függelék

## Döntés

1. T18 és T20 a „nincs végrehajtható algoritmus" jelzést kapja (az S2-30/0027 minta):
   az `Evidence.executeLevelIds` üres, a katalógusban csak WATCH+PREDICT mód van.
   Indoklás: T18 döntési téma (mikor éri meg a közvetlen címzés), T20 számítási
   téma (képlettel számolt maradék) – egyikhez sem tartozik játékos által
   végrehajtható lépéssorozat, csak megfigyelés és jóslás.
2. Az INSERT_POSITION jóslás-dekoyok sorozat-illesztéssel készülnek
   (`BuggyDecoys.insertPosition`, a HEAP_BUILD_NEXT/BUCKET_INDEX-szabály mintájára):
   a referencia j-edik INSERT-döntéséhez a hibás futás j-edik INSERT-válasza a csali,
   ha eltér és jelölt. Ez fedi T13/T18/T19/T21/T22 minden beszúrás-kérdését.
3. CHALLENGE az S3-03 szabály kiterjesztésével mind a nyolc végrehajtható témán
   (T13–T17, T19, T21, T22): mindegyik műveletsor-visszajátszás (műveletkártyák),
   ezért a tankönyvi keret (1,0-s szorzó) mindenhol pontosan illeszkedik.
   T18/T20 kapuoldalon az üres–üres ágon megy át, külön kihívás-keret nélkül.
4. T14–T17 és T20 trace-e nem tartalmaz döntési pontot, ezért a szint PREDICT-módja
   kérdés nélkül pereg le; a tévhitek ezeken a témákon a VÉGREHAJTÁS-bírálatban
   (`StepJudge.judgeExecute` modell-hozzárendelés) és a kvízbankban jelennek meg.

## Következmény

- `Level.predictModels` a T13–T22 modelleket adja vissza; az `AlgorithmRegistry`
  mind a 12 új eljárást decoy-hátterű választóval regisztrálja (T20 kettő
  `QuestionSelector.all()`-lal, mert ott nincs döntés).
- `GateCheck`: T13–T17/T19/T21/T22 a katalógus EXECUTE-szintjeivel egyezik;
  T18/T20 az üres–üres „nincs végrehajtható" ágon megy át.
- Új hamis-modell azonosítók: SET_APPEND/PREPEND, STACK_OVERWRITE/CLEAR_ON_POP,
  QUEUE_OVERWRITE/CLEAR_ON_DEQUEUE, LIST_REVERSED_RELINK/INSERT_TAIL,
  OBJECT_ALLOC_TAIL/FREE_APPEND, LCRS_SWAPPED/REVERSED, DIRECT_SHIFTED/PROBE,
  CHAIN_SHIFTED/TAIL, LINEAR_OVERSHOOT, QUADRATIC_LINEAR, DOUBLE_LINEAR_STEP,
  DOUBLE_DOUBLE_STEP (pszeudokód-sorszámok a `BuggyDecoys.LINES` táblában).
- `CodeTrack`: a 13 új eljárás egy-egysoros pszeudokóddal szerepel (a teljes
  számozott pszeudokód a nézet-storyk (S4-07/S4-08) hatásköre, itt csak a
  `CodeTrackTest` által megkövetelt kulcsok: `proc.*`, `code.*.1`).
- `Narration`: az S4-09 hozza az első kártya-/próba-/jegyzet-narrációt
  (`narr.card/probe/divide/multiply/trap/coprime/chainLink/loadFactor/waste/
  allocCell/freeCell/noRoom/overflow/underflow`); a placeholderek a meglévő
  általános készletből jönnek (`{name}`, `{value}`, `{key}`, `{pos}`, `{n}`,
  `{count}`), ezért az `I18nBundleTest` érintetlenül zöld marad.
