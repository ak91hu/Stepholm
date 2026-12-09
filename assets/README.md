# assets

Generált erőforrások. Kézzel ne szerkeszd őket.

- `sfx/*.wav` – `./gradlew :core:generateSfx` (recept: `codeworld.audio.SfxCatalog`, spec 8. fejezet)
- `audio/android/*.ogg`, `audio/web/*.mp3`, `audio/provenance.json` – `tools/audio` (spec 8A. fejezet); minden fájlnak
  eredettétele van, a hangkapu (`tools/audio/gate.py`) zöld
- `plates/`, `sprites/` – `tools/art` jelenet-szkriptek (spec 9. és 13. fejezet); `manifest.json`
- `ui/kit/<elem>@<n>x.png`, `ui/kit/ui_kit.json` – `tools/art/ui_kit.py` + `tools/art/gate/ui_gate.py` (spec 9.4);
  premultiplikált alfa
- `fonts/` – csak ha az S1-09 döntése szerint kell (TTF + licencszöveg)

Fájl- és mappanév, metaadat nem tartalmazhat tárgy-, kód-, félév- vagy intézménynevet (`./gradlew forbiddenTerms`).
Ez a mappa a `lwjgl3` modul munkakönyvtára (`run` task) és a classpath része.
