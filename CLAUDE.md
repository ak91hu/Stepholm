# CodeWorld – projektmemória (Claude Code)

Egy egyetemi algoritmus-tematika (47 téma) tananyagát lefedő, végtelen, adaptív oktatójáték
fotorealisztikus, előre renderelt világban, saját szintézisű adaptív zenével, magyar és angol felülettel, Feladatműhellyel
(felkészítés kétrészes algoritmikus feladatokra). Célplatform: böngésző (gdx-teavm) és Android; asztali csak fejlesztésre. Spec: v3.4 (végleges).
A teljes specifikáció: `docs/spec/CodeWorld_Spec.docx`, szövegként: `docs/spec/spec.md`.
Ha a kettő ellentmond ennek a fájlnak, a spec az irányadó; az ellentmondást írd be a `docs/decisions/` alá.

## Modulok
- `core/`  – tiszta Java (toolchain 25, `options.release = 17`), NINCS libGDX-függősége. Csomagok: `codeworld.algo` (algoritmusok + trace),
  `codeworld.game` (játékszabályok, módok, pontozás), `codeworld.curriculum` (témák T01–T47, lefedettség),
  `codeworld.content` (szintek, magyar szövegek), `codeworld.audio` (hangszintézis), `codeworld.gate` (sprint-gate),
  `codeworld.learn` (tudásszint, adaptív motor, felejtés, feladatgenerátorok, hibás modellek),
  `codeworld.i18n` (`Msg` formázó, `Numerals`, nyelvváltás), `codeworld.puzzle` (Feladatműhely: generátor, referencia- és független megoldás).
- `gdx/`   – libGDX megjelenítés: képernyők, renderelők, input, UI. Csak a `core` publikus API-ját használja.
- `lwjgl3/` – asztali indító (`codeworld.lwjgl3.DesktopLauncher`), VisualProbe kapcsolók (csak fejlesztés).
- `web/` – gdx-teavm 1.6.2 (JS, később Wasm GC) indító és betöltő. `android/` – AGP 9.5.1, AAB, natív-ellenőrzés.
- `tools/art/` – Python + Blender bpy 5.0.1 jelenet-szkriptek, UI-anyagkészlet (`ui_kit.py`), fotoreál és UI-kapu (`gate/`); nem Gradle-modul.
- `tools/audio/` – Python 3.11 + numpy/scipy hangszintézis (zene, jelzések, diegetikus, ambiens) és hangkapu; ffmpeg a kódoláshoz.
- `tools/ci/` – egyfájlos Java ellenőrzők (tiltott kifejezések, márkanév); `config/forbidden-terms.sha256`, `config/forbidden-brands.sha256`.
- `tools/puzzles/` (Feladatműhely-prototípus, arany adatok), `tools/i18n/` (számnév-prototípus, arany adatok) – Python 3.11.
- `assets/` – generált assetek: `plates/`, `sprites/`, `ui/kit/` (a `tools/art` renderjei), `manifest.json`, `sfx/*.wav`,
  `audio/android/*.ogg`, `audio/web/*.mp3`, `audio/provenance.json`, `fonts/`.
  Kézzel szerkesztett bináris asset nincs; minden kép a pipeline-ból, minden hang a szintézisből jön.

## Architektúra – nem alkuképes szabályok
1. Minden algoritmus egy `Trace`-t állít elő (rögzített, determinisztikus lépéslista, `Step` sealed interface).
   Az algoritmus a `Traced*` adatszerkezeteken dolgozik, így a trace a futás mellékterméke, nem kézzel írt lista.
2. A megjelenítés a trace-t JÁTSSZA LE (`TracePlayer`); algoritmust soha nem futtat frame-ben.
3. A játékos minden lépését a `StepJudge` ítéli meg a trace következő elvárt lépéséhez képest.
4. Bemenetek seedből generálódnak (`SeededInputs`); ugyanaz a seed ugyanazt a trace-t adja.
5. Modulhatár: `core` nem függhet `com.badlogic..`-tól (fordítási szinten kizárt); csomagszintű szabályok
   ArchUnit-tesztben (`ArchitectureTest`): `algo` nem függ `game`/`content`/`gate`-től; nincs csomagciklus.
6. Nincs globális változtatható állapot (nincs static mutable mező, nincs singleton eseménybusz).

## Kódolási szabályok
- Java nyelvi szint 17 a `core`-ban és a `gdx`-ben (a TeaVM és az Android miatt): record, sealed igen; switch-mintaillesztés
  és más Java 21+ nyelvi elem nem. Azonosítók angolul (CLRS-eljárásnevek), UI-szöveg magyarul és angolul
  (`core/src/main/resources/i18n/messages_{hu,en}.properties`, UTF-8); a felületi eljárásnevek magyarul a magyar kiadás,
  angolul a CLRS szerint (`i18n/terms_{hu,en}.properties`, spec C. függelék).
- Nincs wildcard import, nincs `System.exit` a `core`-ban (kivéve `gate` main), nincs kikommentelt kód.
- Publikus API-hoz rövid Javadoc; belső kódhoz komment csak ha a "miért" nem nyilvánvaló.
- A `core` fordítása `-Werror`-ral megy: figyelmeztetés = hiba.

## Hang, felület, azonosítás (v3.3) – nem alkuképes
1. Minden hang saját, determinisztikus szintézis; külső hang csak a spec 8A.1 engedélylistája szerint (CC0, kivételesen
   CC BY stáblistával), eredetnyilvántartással. Tilos: CC BY-NC, Sampling+, CC BY-SA, GPL, Sonniss, generatív AI; letöltés nincs.
2. Hangkapu (`tools/audio/gate.py`): zene −18 LUFS, teljes kimenet −18 ± 2 LUFS, valódi csúcs ≤ −1 dBTP, varrat nélküli hurok,
   mono-veszteség ≤ 3 LU. Nincs ének, beszéd, narráció; hibás válaszra nincs büntető zenei jelzés.
3. A zenei logika (`codeworld.audio.music.MusicDirector`) a core-ban, mintapontos `MixPlan`-nel; a platform csak végrehajt.
4. A kezelőszervek renderelt tárgyak (`tools/art/ui_kit.py`, UI-kapu); vektoros csak a szöveg és a fókuszgyűrű. NinePatch
   ≤ 2,0× nyújtás, premultiplikált alfa, szöveg-kontraszt a valódi háttéren ≥ 4,5 : 1.
5. A tematikát adó tárgy neve, kódja, félévjele és az intézmény neve sehol nem szerepelhet (kód, szöveg, metaadat,
   fájlnév, áruházi leírás, commit-üzenet). A `forbiddenTerms` kapu (`check`, `sprintGate`) ellenőrzi; a listát
   (`config/forbidden-terms.sha256`) csak hash-sel bővítsd, a kifejezést soha ne írd le.

## Kétnyelvűség és Feladatműhely (v3.4) – nem alkuképes
1. Magyar (hu-HU) és brit angol (en-GB), egyenrangúan: minden szöveg mindkét nyelven, önállóan megírva; gépi vagy szó szerinti
   fordítás tilos. Hangnem: HU tegező, EN second person, plain English; konkrét visszajelzés, általános dicséret nélkül.
2. Szakszó csak a `terms_{hu,en}.properties`-ből (HU: a magyar kiadás, EN: CLRS); a pszeudokód sorszámozása a két nyelven azonos.
3. Szám + toldalék / névelő csak a `Msg` számnév-formázóival (`{n, hu:ins}` → „6-tal”, `{n, en:art}` → „an”); kézzel írt
   „6-al”, „a 5” hiba. A `Numerals` arany adatai: `tools/i18n/numerals.py --test`.
4. Hiányzó kulcs = build-hiba; kulcs-, helyőrző- és terminológia-egyezés, hunspell (hu_HU, en_GB), hossz-keret, pszeudo-lokalizáció a `check`-ben.
5. Renderben nincs nyelvfüggő felirat; táblák, címkék szövege vektoros réteg.
6. A Feladatműhely minden feladata saját (történet, bemenet, generátor, referencia- és független megoldás). Külső feladatnaptár
   szövege, példája, bemenete nem kerülhet a repóba és a játékba; a felület és a mód neve nem utánoz más oldalt (`forbiddenBrands`).
7. Kódfuttatás a játékban nincs: a játékos saját környezetben dolgozik, a játék a választ és a stratégiát ellenőrzi.

## Tanítási és játékszabályok (v3.2) – nem alkuképes
1. Minden generált feladat helyes válasza a referencia-implementáció trace-e; minden rossz opció egy hibás
   algoritmus-modell (`BuggyModel`) valódi lépése, saját tévhit-magyarázattal. Választ kézzel nem írunk.
2. Lépcső: Megfigyelés → Jóslás → Kiegészítés → Végrehajtás → Végtelen gyakorlás → Mesterpróba; tudásszint 0–5 a spec 3.3
   szerint. Az adaptív motor a 3.5 képleteit használja (célzott P = 0,75, sáv 0,70–0,85); a számokat ne „hangold” kézzel.
3. Nincs reklám, lootbox, energia, büntetés kihagyott napért, időnyomás a tanulási módokban (spec 3.8).
4. Minden tanítási tartalom (cél, invariáns, kötelező esetek, mesterszint) a spec 12. fejezetéből jön.

## Tesztelés
- JUnit 6 + AssertJ. Minden algoritmushoz: (a) helyesség referencia-implementációval vagy ismert
  eredménnyel, (b) seedelt véletlen tesztek (≥200 seed, `@ParameterizedTest`), (c) trace-visszajátszási
  konzisztencia (a trace a kezdőállapotból pontosan a végállapotot adja), (d) az adatszerkezet invariánsai
  minden lépés után (kupac-, BST-, piros-fekete-, B-fa-tulajdonság), (e) lépésszám-korlátok (pl. beszúró
  rendezés: legfeljebb n(n−1)/2 összehasonlítás).
- `core` lefedettség: sor ≥ 90%, ág ≥ 80% (JaCoCo, a `check` része).
- Hibát a megvalósításban javíts, ne a tesztet gyengítsd. Teszt csak akkor módosítható, ha bizonyíthatóan hibás,
  és ezt a commit üzenet megindokolja.

## Sprint-protokoll (az orchestrátor = a fő session)
A sprint száma N. Állapot: `SPRINT_STATUS.md` (egyetlen igazságforrás; minden story után frissítsd és commitold).
1. `git status` tiszta? Ha nem: értsd meg, fejezd be vagy commitold. Ág: `sprint/N` (ha nincs, hozd létre `main`-ből).
2. Ha nincsenek `stories/SN-*.md` fájlok: tervezés. A spec "Sprint N" táblázatából a `stories/_TEMPLATE.md`
   alapján hozd létre őket, vedd fel a `SPRINT_STATUS.md`-be, commit: `chore(SN): sprint backlog`.
3. Story-nként, sorrendben (TODO / IN_PROGRESS státuszúak):
   A story-k sorrendje a `SPRINT_STATUS.md` táblázatának sorrendje (függőségi sorrend), nem a sorszám.
   a. Státusz → IN_PROGRESS. A story `agent:` mezője szerinti subagentnek add át: story fájl útvonala +
      az elfogadási kritériumok + a releváns spec-fejezet.
   b. Visszatérés után futtasd: `./gradlew check`. Piros → vissza ugyanannak az agentnek a hibakimenettel.
   c. Zöld → `qa-reviewer` agent: ellenőrzi az elfogadási kritériumokat és a szabályokat. Eredmény PASS/FAIL + lista.
   d. FAIL → a megállapításokkal vissza az implementálóhoz. Legfeljebb 3 kör; utána BLOCKED + ok a
      `SPRINT_STATUS.md`-ben, és folytasd a következő, nem függő storyval. BLOCKED story-hoz a sprint végén térj vissza.
   e. PASS → státusz DONE, commit: `feat(SN-xx): <rövid leírás>` (vagy `fix`/`test`/`build`/`docs`).
4. Minden story DONE → `./gradlew sprintGate -Psprint=N`. Hiba esetén javítás a fenti ciklussal.
5. Gate zöld → `docs/sprints/SN-review.md` (mi készült el, tesztszám, lefedettség, ismert korlátok), commit,
   majd `git checkout main && git merge --no-ff sprint/N -m "merge: sprint N"` és `git tag sprint-N`.
6. Záró ellenőrzés: futtasd újra `./gradlew sprintGate -Psprint=N` a `main`-en, majd `git status --porcelain`
   (üres kell legyen) és `git tag --list sprint-N`. Ezek kimenete legyen a transcript utolsó eredménye.

## Git
- Conventional Commits, story-azonosítóval. Egy story = legalább egy commit; nagy story bontható.
- TILOS: `git push`, `git reset --hard`, `git clean`, history átírás (rebase, amend publikált commiton),
  `--no-verify`. Távoli repót nem konfigurálsz.
- Generált kimenet (build/, .gradle/) nem kerül verzió alá; `assets/sfx/*.wav` igen (determinisztikusan generált).

## Környezeti problémák
Ha a munka a környezet miatt lehetetlen (nincs JDK 17+ a Gradle-hez, nincs hálózat a Maven Centralhoz vagy a
services.gradle.org-hoz, nincs grafikus kijelző és a VisualProbe kell): írd a pontos parancsot és hibaüzenetet a
`BLOCKED.md`-be, commitold, és állj meg. Ne kerüld meg a gate-et, ne kapcsold ki a teszteket.
Grafikus kijelző hiányában a gate `-PskipVisual=true` kapcsolóval futtatható; ezt a sprint-review-ban jelezd.
Android SDK hiányában a platform-story BLOCKED, a gate `-PskipAndroid=true` kapcsolóval fut; Blender (bpy 5.0.1, Python 3.11)
hiányában az art-story, ffmpeg (libvorbis, libmp3lame) vagy numpy/scipy hiányában az audio-story BLOCKED. Mindkettőt a sprint-review jelzi; a többi story folytatódik.

## Verziók
A pontos verziók egyetlen helyen: `gradle/libs.versions.toml`. S1-01 ellenőrzi, van-e újabb stabil patch
(Maven Central `maven-metadata.xml`). Frissítés csak stabil kiadásra, `docs/decisions/` bejegyzéssel.

## Hasznos parancsok
- `./gradlew check` – tesztek, ArchUnit, JaCoCo
- `./gradlew :core:generateSfx` – hangeffektek újragenerálása
- `./gradlew :lwjgl3:run` – játék indítása
- `./gradlew :lwjgl3:run --args="--probe=<screen> --out=docs/visual/sprint-N/<név>.png"` – képernyőkép
- `./gradlew sprintGate -Psprint=N` – sprint-gate
- `./gradlew :web:build` – webes build; `./gradlew :android:bundleRelease` – Android AAB
- `python tools/art/gate/lint_all.py -- --norm out.json` – anyag/fény/kamera linter; `python3 tools/art/gate/metrics.py <png>` – képmérés
- `java tools/DocxExtract.java docs/spec/CodeWorld_Spec.docx . --verify-only` – a vezérlőfájlok egyezése a spec-kel
- `./gradlew forbiddenTerms forbiddenBrands` – tiltott kifejezések és márkanév (önteszttel)
- `python3 tools/i18n/numerals.py --test` – számnév-formák; `python3 tools/puzzles/workshop.py build/workshop.json` – P01–P03 arany adatok
- `python3 tools/audio/build_reference.py build/audio && python3 tools/audio/gate.py build/audio/gate_audio.json` – hang + hangkapu
- `python tools/art/ui_kit.py -- --out build/ui/ui_kit@3x.png` és `python3 tools/art/gate/ui_gate.py build/ui/ui_kit@3x.png assets/ui/kit` – UI-készlet + UI-kapu
