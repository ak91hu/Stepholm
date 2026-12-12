# 0019 – Zenemotor: MixPlan-végrehajtás asztalon és weben, MP3-kalibráció

Dátum: 2026-12-12 · Story: S2-23 · Állapot: elfogadva

## Helyzet

A core `MusicDirector` mintapontos `MixPlan`-t ad (S1-18 kész), de nincs platform-motor,
amely végrehajtaná: kell egy gdx-es `MusicEngine` interfész terv-kiértékeléssel, egy
asztali keverő a WAV-mesterekre, egy Web Audio-motor TeaVM-mel, az MP3 dekóder-eltolás
kalibrációja, és a képernyők bekötése (Szabad / Fókusz / Gyakorlás, döntés-duck, jelzések).

## Döntés

1. `gdx/audio`: `MusicEngine` (szektor/állapot indítás, profil-, állapot-, döntés-,
   jelzés-hívások, Zene busz hangerő, szünet/folytatás, saját mintaóra),
   `PlanEvaluator` (a terv rampaiból ütemezett `AutomationEvent`-ek; kiértékelése
   megegyezik `MixPlan.gainDb`-vel — a gdx-teszt ±0,1 dB-en belül, 2000+ mintán,
   rétegváltással, döntés-duckkal és átfedő jelzésekkel ellenőrzi),
   `Mp3Calibration` (impulzus-keresés, eltolásmérés, hurokpont-képletek),
   `GdxAudioDeviceMusicEngine` (asztali: saját keverés `AudioDevice`-ra a
   `build/audio/master/*.wav` mesterekből; réteghangok + legfeljebb 12 jelzéshang,
   mester-korlátozó −1 dBTP), `SilentMusicEngine` (próba, gesztus előtti és
   mester-hiányos állapot), `MusicWiring` + `MusicTracker` (képernyő → profil,
   képkockánkénti döntés-követés).
2. Asztali hangkép: 1. szektor = 5 stem (`mus_rail_L0`–`L4`); menü = `mus_menu`,
   többi szektor = `mus_theme_sN` — ezek egykeverékes ágyak, csak a Zene buszon át
   szólnak (a réteg-duck rájuk nem bontható; S2-ben csak az 1. szektor játszható).
  Jelzések minden témában a `stg_rail_*` pufferek (a menütéma F dúrjához is a
   pályaudvari készlet szól — fejlesztői egyszerűsítés).
3. Hiányzó mesterek (`build/audio`, nem verziózott) → néma motor + `Gdx.app.log`,
   nem hiba: a játék hang nélkül indul. `OutOfMemoryError` betöltéskor ugyanígy néma.
4. Web (`web/audio`, `WebAudioMusicEngine`): stemenként `AudioBufferSourceNode`
   közös `start(when)`-nel; `loopStart`/`loopEnd` a manifest-mintákból
   (4096 körbefordított előtag/utótag + mért MP3-eltolás) másodpercbe váltva;
   réteg- és busz-`GainNode`-ok; `LINEAR_DB` és `EQUAL_POWER` görbék
   `setValueCurveAtTime`-mal (`PlanEvaluator.toValueCurve`).
   Teljes mód (1. szektor): állapot-ágy (`mus_rail_stateN`) + L2 dallamstem;
   a döntés-duckot az L2-szár hordozza (−6 dB). Menü/többi szektor: egykeverékes ágy,
   döntés nincs. Takarékos mód (`deviceMemory < 4` vagy iOS): csak az ágy,
   döntés-duck a teljes zenére −3 dB (spec 8A.6). A hang a S01-gesztusig nem indul:
   a kontextus `pointerdown`/`keydown`-ra old fel, a függő indítás addig vár.
5. Kalibráció: indításkor `calib_impulse.mp3` (impulzus a 4800. mintán) dekódolása,
   csúcsmérés, `loopStart/End = 4096 + eltolás (+ hurokhossz)` minden stemre.
   Mért értékek ezen a gépen: Chrome (rendszer) eltolás **0 minta** (48000 hosszú
   dekód, csúcs 0,38); Firefox (Playwright-build 162) eltolás **576 minta**
   (49007 hosszú dekód) — a korrekció nélkül a Firefox hurkai ~12 ms-ot csúsznának.
   Safari Windowson nem futtatható (lásd a sprint-review-t).
6. Bekötés (`CodeWorldGame.pollMusic`, képernyőfájlok érintése nélkül):
   főmenü + szektortérkép = menütéma/Szabad; Megfigyelés/Jóslás = Fókusz (WATCH →
   OBSERVE-leképezéssel); Végrehajtás = Gyakorlás; világállapot a `WorldState`-ből;
   Jóslás-kérdés nyit/zár → `decisionOpened/Closed` (+ Fókusz L2 csak feladatok
   között); helyes válasz → `correct`-jelzés; **hibás válaszra nincs zenei jelzés**
   (csak a meglévő `predict_fail` SFX). Hangerő: a `Services.volume` hajtja a Zene
   buszt minden képkockában; külön Zene/Környezet/Felület csúszka későbbi story.
7. Tesztelés: JVM-tesztek (`PlanEvaluator`, `Mp3Calibration` szintetikus impulzussal,
   motorkeverés néma `AudioDevice`-zel, `MusicWiring`/`MusicTracker` rögzítő motorral —
   GL nélkül); Playwright (`web/e2e/mp3-calibration.spec.mjs`): Chromium (rendszer
   Chrome) + Firefox (ha van: `FIREFOX_PATH` vagy Playwright-build) zöld; a telepített
   márkás Firefox a `-juggler-pipe` profillal nem indul, ezért a mátrix a
   Playwright-buildet használja.

## Következmény

- Új fájlok: `gdx/.../audio/*` (8 + 4 teszt), `web/.../audio/*` (2),
  `web/e2e/*` (Playwright-spec, saját `package.json`-nal, `node_modules` nélkül).
- Érintett meglévők: `CodeWorldGame` (motor-életciklus + `pollMusic`),
  `WebLauncher` (web-motor beültetése, 3 sor). `index.html`, `android/`, `content/`,
  `puzzle/`, `tools/audio` nem változott.
- Hangkapu a döntéskor zöld: `AUDIO GATE PASSED (34 tétel)` (a +1 a menütéma S2-28-ból).
- Ismert korlát: a `sprint/2` workdirben a történet írása közben a testvér-storyk
  félkész, nem forduló fájlokat hagytak (`MainMenuScreen`, `LibGdxHaptics`…);
  mire a motor elkészült, a testvérek is landoltak, így a `./gradlew check`
  a story végén zöld (`BUILD SUCCESSFUL`).
