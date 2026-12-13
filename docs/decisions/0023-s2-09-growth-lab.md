# 0023 – Növekedési verseny képernyő, Labor (S2-09)

Dátum: 2026-12-12 · Story: S2-09 (gdx-engineer) · Függ: S2-08, S2-10, S2-17 (kész)

## Helyzet

A T01/T02 versenyfutás magja készen állt (`GrowthRace`, `GrowthFunction`,
kérdések, kvízbank), de nem volt labor-képernyő: sem grafikon, sem kártyarendezés,
sem állítások, sem a mért számok táblázata.

## Döntés

1. `GrowthLabModel` (tiszta, JVM-tesztelt): grafikon-leképezés (x: n = 2…64,
   y: 0…2016), 8 kártya 6 Θ-osztályba (két megosztott hellyel: Θ(n²) és Θ(n)),
   legközelebbi hely, szomszédos-pár ítéletek sorrend + betételi sorszám szerint,
   `ThetaWitness`-hez tört/tizedes parse (`Ratio`), 6 állítás (O/Th/Om igazság a
   `Claim.holds` szerint).
2. `GrowthLabScreen` három füllel (Grafikon | Sorrend | Állítások):
   - Grafikon: mért pontok fordított bemeneten (`GrowthRace`, seed 0) + szaggatott
     elméleti görbék (n(n−1)/2, n·lg n); n = 32-nél a 496 és 160 felirat (elméleti
     értékek); csúszka 2…64; n ≥ 48-nál csak számlálás fut (nincs race-animáció);
     Táblázat-nézet ugyanazokkal a számokkal (3×21 sor, kijelölt n, ↑/↓ járja).
   - Sorrend: húzható kártyák (ejtéskor a legközelebbi helyre ugranak), közös hely
     azonos osztálynak, páronkénti ✓/✕ a helyek határain + kártyajelölés,
     billentyűzet (←/→, 1–6, Del).
   - Állítások: O/Th/Om sorok ✓/✕ gombokkal (marker-alakzatok, 9.4), haladó
     tanúmezők (c1, c2, n0; tört és tizedes is) `ThetaWitness`-ellenőrzéssel
     a 3n²+5n Θ n² páron.
   - Belépés a szektortérképről: Labor-gomb + L billentyű (a főmenü 5 elemmel
     szétnyújtaná az üvegpanelt a 2,0-s nyújtási kapu fölé, ezért nem oda került).
   - Háttér: a Rendezőpályaudvar elmosott plate-je.
3. Nulla új i18n-kulcs helyett `hud.lab.*` tíz kulcs mindkét nyelven (a KEY_LITERAL
   csak ezeket az előtagokat ellenőrzi; a `level|hint|...` provenance-kényszer így
   nem vonatkozik rájuk). `map.hint` + `map.levelHint` bővítve („· L: labor/lab”).
   A Θ/Ω jelek nincsenek a fontban → ASCII „Th”/„Om”; a ⌫ sincs → „←”.
4. T01/T02 Megfigyelés és Jóslás: a `LevelCatalog` gazdagított trace-ei az
   `ArrayLevelScreen`-ben már működnek (`growth-t01` probe: STEP_COUNT-kérdés
   mért opciókkal, zöld).
5. Kontraszt-tanulságok (probe-kapuval igazolva): 1552 px-es üveg-nine-patch
   4,6×-nyúlna → `Surfaces.band`; szövegdoboz nem lóghat túl a chipen; a pontokra
   rajzolt felirat a legfényesebb 10% miatt mindig megbukik → a chip a pontok FÖLÉ
   kerül; sötét tinta világos rézgombon csak feszes dobozzal menne át → a kis
   jelek marker-alakzatok.

## Következmény

- Új: `GrowthLabModel` (+ `GrowthLabModelTest`: osztályok, legközelebbi hely,
  szomszédpárok, állításigazság, tanú-parse, leképezés, 496/160-értékek),
  `GrowthLabScreen` (grafikon, sorrend, állítások, táblázat), belépés
  (szektortérkép-gomb + L), `showLab`, probák: `growth-race`, `growth-order`,
  `growth-claims`, `growth-t01` — mind kapu-zöld.
- `./gradlew check` zöld (köztük az i18n-kapuk az új kulcsokkal).
