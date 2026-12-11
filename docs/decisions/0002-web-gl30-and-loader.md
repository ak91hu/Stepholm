# 0002 – Web: a `useGL30` helye és a saját betöltő (S1-13)

Dátum: 2026-12-09 · Story: S1-13 · Érintett: `web/`

## Ellentmondás
Az S1-13 elfogadási kritériuma a `useGL30 = true` beállítást a `gdxTeaVM {}` blokkba kéri. A gdx-teavm 1.6.2
Gradle-pluginjének DSL-jében (`GdxTeaVMExtension`, `GdxTeaVMJsExtension`) ilyen tulajdonság nincs; a WebGL 2
kapcsolója futásidejű beállítás: `WebApplicationConfiguration.useGL30` (alapértéke igaz, ezt írja a spec 6. fejezete is).

## Döntés
- `useGL30 = true` a `codeworld.web.WebLauncher`-ben, kifejezetten beállítva; a `gdxTeaVM {}` blokk a `js("release")`
  célt deklarálja (`mainClass`, `htmlTitle`, `generateIndexHtml = false`, `copyLoadingAsset = false`).
- A plugin által generált `index.html` helyett saját betöltő (`web/src/main/webapp/index.html`), amelyet a `webDist`
  taszk másol a kimenetbe, a build-hash-sel (az `app.js` SHA-256-jának első 8 hex jegye). A betöltő: WebGL 2-ellenőrzés,
  az `app.js` letöltése valós bájtszámmal, lassú kapcsolat jelzése 8 s után, offline / sikertelen letöltés üzenete
  Újra gombbal, PWA-manifest. Wasm GC és funkciódetektálás: P2; service worker: P4.
- A core class-path erőforrásait (`i18n/*`, `audio/music_profiles.json`) a TeaVM `ResourceSupplier`
  (`codeworld.web.CoreResources`) ágyazza a JS buildbe.
- Gradle-wrapper: 9.9.1 marad, a plugin ezzel működik (a 9.7.1-es visszalépés nem kellett).
