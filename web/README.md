# web – böngészős indító (gdx-teavm 1.6.2, JavaScript)

- Build: `./gradlew :web:webDist` (az `:web:build` / `:web:assemble` is ezt futtatja). A plugin saját taszkja
  `gdx_teavm_web_js_release_build` (a `gdxTeaVM { js("release") { … } }` célé); a `webDist` erre épül, és a
  kimenetbe másolja a betöltőt és a PWA-manifestet.
- Kimenet: `web/build/dist/js/release/webapp/` – `index.html` (betöltő), `app.js` (TeaVM), `assets/`,
  `manifest.webmanifest`, `icon.svg`.
- Helyi futtatás: `./gradlew :web:gdx_teavm_web_js_release_run` (helyi szerver, alapból a 8080-as port).
- Belépési pont: `codeworld.web.WebLauncher` → `codeworld.gdx.CodeWorldGame`, WebGL 2 (`useGL30 = true`).
- Döntések: `docs/decisions/0002-web-gl30-and-loader.md`.
