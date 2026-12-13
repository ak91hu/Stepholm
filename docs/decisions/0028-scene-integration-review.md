# 0028 – A render és a játékkód összekötése, review-javítások (S2, S3)

Dátum: 2026-12-13 · Állapot: elfogadva · Érinti: S2-07, S2-19, S2-29, S3-05, S3-07 · Felülírja: 0021 3–4. pont, 0026 szektornyitás

## Amit a review talált

A tesztek zöldek voltak, a játékban mégis:

1. A `rail_sort` és `dispatch` renderek soha nem jelentek meg: a kód `rail_sidings_*` / `rail_buckets_*` nevet keresett,
   és hiány esetén csendben a `rail_game` plate-re váltott.
2. A T04–T12 szintek a beszúró rendezés pszeudokódját, változóit, darus mozgását és narrációját mutatták.
3. A szektortérképről csak a T03 három szintje volt indítható; érintéssel egy sem.
4. A 8-nál nagyobb kulcsok konténerén rossz szám állt (16 helyett 8).
5. A Gyakorlópálya összeomlott a T01-en, a T10–T12-n (hiányzó nehézségi létra) és a saját sorszám nélküli tévhiteknél.
6. A betűkészletből hiányzott a ↔, ⌊⌋, Θ, Ω jel.

## Döntések

- **Nincs csendes fallback.** A téma plate-jét a `SidingLayout` adja meg; hiányzó fájl a `SidingLayoutTest`-ben bukik.
- **Keretezés (`SceneFrame`).** A mellékvágányos, edényes és diszpécser-plate 0,8-szoros, függőlegesen eltolt: ami a témához
  kell, a HUD-sávok közötti szabad részbe esik. A kimaradó szélt a plate tükörképe folytatja.
- **Két nézet.** Ábra (kupacfa, hívásfa, segédtömbök) és Jelenet (fotó); V billentyű vagy a gomb vált. Jelenettel indul: T04,
  T09, T10–T12. Végrehajtásban az ábra marad, mert ott a cellákat kell megérinteni. A Kihívás nem jelöl vizsgált cellát.
- **`CodeTrack`** (core): a trace hívásaiból és lépéseiből adja az aktuális eljárást, sort és változókat.
- **Kulcsok:** amit a stencil nem mutat (0, 8 fölött, tört), azt vektoros tábla írja a konténerre. A C tömb indexe 0-tól indul.
- **Szektornyitás:** az a szektor nyitott, amelynek van kész szintje (spec S03: 1–2. szektor elérhető).
- **Előfeltételek és létrák** a spec 12. fejezetéből: T10 ← T05 (n = 7–15), T11 ← T01 (6–15), T12 ← T06 (8–15).
- **Vissza gomb** minden képernyőn (az Esc megfelelője), hogy a játék billentyűzet nélkül is végigjátszható legyen.

## Ellenőrzés

`./gradlew :lwjgl3:run --args="--probe=smoke --out=build/smoke.png"`: minden szint minden módban és minden gyakorlótéma, váltakozó
világállapottal, lépésenként kirajzolva. A próbák nem írnak a játékos mentésébe.
