# Sprint 1 – review: „Járható váz: beszúró rendezés Megfigyelés és Jóslás módban”

Zárva: 2026-12-11, ág: `sprint/1` → `main`, tag: `sprint-1`.

## Mi készült el

Mind a 20 story DONE (sorrend és megjegyzések: `SPRINT_STATUS.md`).

- **Build és kapuk** (S1-01, S1-03, S1-17): Gradle-wrapper, verziók egy helyen, JaCoCo, ArchUnit, tiltott
  kifejezések és márkanév kapuja önteszttel, `sprintGate`.
- **Platformok** (S1-13, S1-14): gdx-teavm 1.6.2 webes build, Android AAB 16 KB-os natív-igazítás ellenőrzéssel;
  a webes változat GitHub Pagesre kerül (`.github/workflows/pages.yml`, döntés: `docs/decisions/0006-web-hosting.md`).
- **Mag** (S1-02, S1-04, S1-05, S1-06, S1-16): tananyag-modell T01–T47, trace-mag, beszúró rendezés (T03) trace-szel,
  `StepJudge`, módok és pontozás, didaktikai lépcső, végtelen gyakorlás, hibás modellek.
- **Hang** (S1-07, S1-18): saját szintézis, hang-pipeline, hangkapu, a Rendezőpályaudvar zenéje és ambiense.
- **Szöveg** (S1-08, S1-20, S1-09): magyar és angol felület, T03-szintek, számnév-formázó, helyesírás-ellenőrzés,
  ékezetes betűk; a termék neve Stepholm (döntés 0005).
- **Látvány** (S1-15, S1-19): a Rendezőpályaudvar öt világa teljes minőségben (Cycles, 3200 × 1440, low/mid/high + blur,
  alfa, horgonyok), 285 előszorzott alfájú konténer-, kulcs- és darusprite eltolás-adatokkal, manifest 664 fájllal;
  fotoreál UI-anyagkészlet és NinePatch-skin a UI-kapuval.
- **Játék** (S1-10, S1-11, S1-12): főmenü, szektortérkép, beállítások, szintképernyő trace-visszajátszással,
  Megfigyelés és Jóslás mód, HUD, VisualProbe; README teaser-képekkel.

## Mérőszámok

| | |
|---|---|
| Tesztek | core 1850, gdx 47, web 206 – mind zöld, kihagyott nincs |
| `core` lefedettség (JaCoCo) | sor 98,8 %, ág 94,2 % (küszöb: 90 % / 80 %) |
| Rail-kapu | `docs/art/gate-S1.md`: 5/5 plate PASS, lint 0 eltérés, manifest 0 eltérés, determinizmus 18/18 azonos fájl |
| Probe-képek | `docs/visual/sprint-1/`, 11 kép; minden szövegfutam ≥ 4,5 : 1 (nagy szöveg ≥ 3 : 1), nyújtás ≤ 2,0× |
| Renderidő | plate-ek 3,8 h (1. világ 103 perc, a többi 27–35 perc), sprite-ok 4,1 h; Cycles CPU, 6 GB RAM |
| Sprint-kapu | `./gradlew sprintGate -Psprint=1` zöld, `-PskipVisual` és `-PskipAndroid` nélkül |

## Ismert korlátok

- A HUD-feliratok kontraszt-tartaléka a szintképernyőn csak +0,12–0,19 a 4,5 : 1 fölött; a matt üveg füstje ezért
  sötétebb (a token 0,58-szorosa). Egy újabb plate-render után a probe-kontrasztot újra kell mérni.
- A determinizmus-ellenőrzés csökkentett futás (3. világ, 640 × 288, 8 minta, 4 sprite); a teljes render nem fut le
  kétszer.
- Az 1. világ (hajnal, köd) mikrorészlet-mérőszáma alacsony (p10 5,2); ez a világ csak tájékoztató a kapuban.
- `gradle.properties`: a configuration-cache problémái csak figyelmeztetést adnak (`warn`); a `sprintGate` ilyen hibáját
  a sprint végén javítottuk. Javasolt `fail`-re állítani.
- A webes csomag az `assets/build.gradle.kts`-t is bemásolja; a webes asset-szűrés későbbi feladat (döntés 0006).
- A szektortérképen két hosszabb felirat („Diszpécserközpont”, „Nyolc konténer, vegyes sorrend”) kisebb betűre szűkül.
- Egy Windows Update újraindítás megszakította az első teljes renderelést; a második, külön folyamatban futtatott
  render hiba nélkül lefutott.
