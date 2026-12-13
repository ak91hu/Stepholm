# 0021 – Fa- és rekurziónézet, segédtömbök és edények (S2-07)

Dátum: 2026-12-12 · Story: S2-07 (gdx-engineer) · Függ: S2-03–S2-06 (kész), S2-25/S2-26 (renderelés folyamatban)

## Helyzet

A rendezés-fejezet szintjei eddig csak a 3D jelenetet és az általános tömbsávot
mutatták. A spec a tankönyvi ábra absztrakt párját is kéri: kupacfa, rekurziós fa,
L/R/C/B sávok ∞ őrszemmel, tíz edény.

## Döntés

1. Tiszta (GL-mentes, JVM-tesztelt) modellek a `gdx/level` csomagban: `HeapLayout`
   (levél-sávos fa, n = 1…31 átfedés nélkül a panelen belül), `RecursionLayout`
   (MERGE-SORT/QUICKSORT-hívások, n = 11 → 21 csúcs a Tágas és a Kompakt panelben is),
   `StepFocus` (Copy/ReadAt/WriteAt/LoadAt/StoreAt/CompareValueAt/Count →
   sáv-cella, BucketAppend → edény), `SidingLayout` (mellékvágány- és edényhorgonyok
   a slot-horgonyokból, plate-választás témánként). Tesztek: `HeapLayoutTest`,
   `RecursionLayoutTest`, `StepFocusTest`, `SidingLayoutTest`.
2. Vékony render-réteg ugyanott: `HeapTreeView` (kupacméret = HEAP_SIZE-regiszter,
   azon túl zöld „rendezett” gyűrű; csere alatt mindkét végpont borostyán mindkét
   nézetben), `RecursionTreeView` (aktív borostyán, lezárt halvány, p‥r címkék),
   `AuxStripView` (tankönyvi név + 1-alapú index, „∞” a `TracedIntArray.label`-ből),
   `BucketStripView` (tíz edény, kulcsok a nyelv tizedesjelével: `Hundredths`,
   HU „,” / EN „.”). Új üzenetkulcs nincs (betűjelek és számok nyelvfüggetlenek).
3. Sáv-elhelyezés: `Hud.EXTRA` (1552×206) a vagonsáv-feliratok fölött, alatta
   `EXTRA_TREE` + `EXTRA_AUX`. Háttérnek nem az üveg-nine-patch való: 1552 px-en
   4,6×-nyúlna (kapu: ≤ 2,0), ezért `Surfaces.band` (blur + smoke-tint, nine-patch
   nélkül) + hajszál-keret shapes-ből. T04: fa + L/R egymás alatt (kompakt sávok);
   T05: teljes sávos kupacfa; T06: teljes sávos rekurziós fa; T07/T08: C|B egymás
   mellett; T09: tíz edény.
4. Jelenet: `LayeredCompositor` témázott előtaggal (`rail_sidings` T04/T07,
   `rail_buckets` T08/T09); a variáns-plate-ek még renderelődnek (S2-25/26, a
   felhasználó külön ablakban futtatja), ezért most a játék-plate szolgál ki
   fallbackként — az absztrakt nézetek így is teljesek. A horgonyokon sematikus
   állapot-dekák (◆) a fókuszált sávon/edényen; a valódi sprite-ok a plate-ekkel
   érkeznek.
5. Probák: `--probe=heap-view` (T05-L1, 30. lépés) és `--probe=merge-view` (T04-L1,
   L/R-allokáció + 6 lépés) — mindkettő kontraszt- és nyúlás-kapuval zöld; a végleges
   képek az S2-12-ben készülnek.

## Következmény

- Új: 4 modell + 4 nézet + 4 teszt a `gdx/level`-ben; érintett: `Hud` (EXTRA
  panelek), `LayeredCompositor` (témázott előtag + fallback), `ArrayLevelScreen`
  (sáv-integráció, `RecursionTree`-cache), `CodeWorldGame` (2 probe),
  `Surfaces.band`.
- `./gradlew check` zöld (köztük 4 új tesztosztály); heap-view és merge-view
  probe-kapu zöld.
