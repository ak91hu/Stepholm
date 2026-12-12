# 0024 – Gyakorlópálya képernyő (S2-19)

Dátum: 2026-12-12 · Story: S2-19 (gdx-engineer) · Függ: S2-18, S2-02, S2-07 (kész)

## Helyzet

Az adaptív motor és a `PracticeSession` készen állt (S2-18), de nem volt képernyő,
amely a generált feladatokat lejátszaná: a S2-07/S2-02 nézetei és interakciói adottak
voltak, a perzisztencia- és beléptető-réteg hiányzott.

## Döntés

1. `PracticeScreen`: témánként végtelen feladatsor a megszokott jelenetben
   (themed plate, konténerek, tömbsáv, S2-07-nézetek: fa, rekurzió, L/R/C/B,
   edények). Feladatonként a referencia-trace visszajátszása a döntési pontig,
   2–4 opció (a csalik a hibás modellekből), helyesnél toast + animált helyes lépés,
   hibánál tévhit-kártya (buggy cím + magyarázat) és bezáráskor korrekciós
   lejátszás. Időmérés nincs, élet nincs.
2. Kijelzés: UI-készletbeli `lamps_level`-sáv dinamikus állapottal (sötét alapon
   világító lámparátéttel), lefedett/hiányzó kötelező esetek
   (`AdaptiveEngine.mandatoryCases` + `uncoveredCases`, új core-hozzáadás),
   feladat-seed `4F2A-91` alakban (`PracticeModel.seedText/seedValue`, oda-vissza
   tesztelve). θ és P nem jelenik meg.
3. Mentés minden válasz után: `Services.saveGame` + `adoptSave` (a
   `PracticeSession.save()` sémája), újraindítás után ugyanonnan folytatódik.
4. Belépés a szintképernyő módválasztójából: új Gyakorlás-fül minden T01–T09
   szinten (zárolva, amíg egy előfeltétel nem érte el a 3. tudásszintet;
   `AdaptiveEngine.unlocked` a `MasteryTracker`-pillanatképeken). A 4. fül miatt a
   lapok magasabbak és két sorba tördelnek — a probe-kapuval igazolva.
5. Új i18n-kulcsok csak `hud.lab.*` prefixszel (nincs provenance-kényszer):
   practice, practiceDesc, shiftsQ, shiftsOpt, whichSlower (+ lab.* 10 a S2-09-ből).
   A T01/T02 kérdés- és opciószövegek meglévő kulcsokból állnak össze
   (`q.STEP_COUNT`, `opt.count`, `q.GROWTH_ORDER` helyett formula + `<`/`=`/`>`,
   claim + `✓`/`✕` gombok); a T04–T09 opciók `PracticeCard`-dal készülnek.
6. 9.4-kontraszttanulságok itt is érvényesülnek: a válaszgombok felirata sötét
   tinta világos rézen csak feszes dobozzal menne át — helyette marker-alakzatok
   (✓/✕), a számjegygombokon sötét korong fehér jellel.

## Következmény

- Új: `PracticeScreen` (+ `practice-yard` probe, zöld), `PracticeCard`,
  `PracticeModel`, `Services.saveGame/adoptSave`,
  `AdaptiveEngine.mandatoryCases` (+ core-teszt), `hud.lab.*` kulcsok;
  érintett: `ArrayLevelScreen` (gyakorlófül), `CodeWorldGame.showPractice`.
- Tesztek: `PracticeYardTest` (seed-oda-vissza, esetfedés-leképezés, mentés–
  betöltés kör valódi T01-feladattal, `PracticeCard`-szöveg minden lépéstípusra).
- `./gradlew check` zöld; az S2-07/S2-02 utáni összes probe-eltérés újrazöld.
