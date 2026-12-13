# 0009 – Törtkulcsok századokban tárolt egészként (T09, edényrendezés)

Dátum: 2026-12-11 · Story: S2-13 (felhasználja: S2-06, S2-16) · Állapot: elfogadva · Előzmény: 0008/15

## Hézag
- A T09 (edényrendezés) kulcsai a [0, 1) intervallumból valók, az edényindex ⌊n·A[i]⌋ (CLRS 8.4).
- A trace-mag (4.2) egész számos (`int[]`, `Step`-rekordok egész mezőkkel); a lebegőpontos kulcs a trace
  determinizmusát (4.4: bitre azonos minden platformon, TeaVM-en is) és a `Step`-ek `equals`-alapú összevetését
  (`StepJudge`) is veszélyeztetné, és ⌊n·0,29⌋-féle kerekítési hibákat hozhatna.

## Döntés
- Egy kulcsot századokban tárolt egészként kezelünk: 0,78 → 78; érvényes tartomány 0‥99
  (`codeworld.algo.trace.Hundredths.valid`). A tankönyvi példák (8.4. ábra: 0,78; 0,17; 0,39 …) két tizedesjegyűek,
  így a tárolás veszteségmentes.
- Az edényindex egész aritmetikával: `Hundredths.bucket(n, k) = n·k / 100` (egész osztás = ⌊n·k/100⌋).
  Mivel 0 ≤ k ≤ 99, az eredmény 0‥n−1; n · 99 jóval az int tartományán belül marad.
- A szint bemenete típusos: `LevelInput.Fractions` (érvénytelen kulcsra kivétel); a generátor
  `SeededInputs.hundredths(n, seed)`.
- Megjelenítés: a felület tizedes alakot mutat a nyelv tizedesjelével (`Hundredths.format(78, ',')` → „0,78”,
  angolul „0.78”); a trace és a narráció paraméterei a tárolt egészet viszik.
- Az összehasonlítás a tárolt egészeken történik, ami a valós értékek sorrendjével azonos.

## Következmény
- Három- vagy több tizedesjegyű kulcs nem ábrázolható; a generátor ezért csak századokat sorsol.
- Az ∞ őrszem (`TracedIntArray.SENTINEL = Integer.MAX_VALUE`) és a századkulcsok nem keverednek: a T09-ben nincs őrszem.
