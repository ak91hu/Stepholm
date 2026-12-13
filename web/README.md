# web – böngészős indító (gdx-teavm 1.6.2, JavaScript + Wasm GC)

- Build: `./gradlew :web:webDist` (az `:web:build` / `:web:assemble` is ezt futtatja). A plugin taszkjai:
  `gdx_teavm_web_js_release_build` és `gdx_teavm_web_wasm_release_build`
  (a `gdxTeaVM { js("release") { … } wasm("release") { … } }` célok); a `webDist` mindkettőre épül, és a
  kimenetből egyetlen kiszolgálható könyvtárat állít össze.
- Kimenet: `web/build/dist/webapp/` – `index.html` (betöltő: Wasm GC funkciódetektálás, automatikus
  JS-visszaváltás, `?backend=js|wasm` kapcsoló), `manifest.webmanifest`, `icon.svg`, megosztott `assets/`
  és `scripts/`, `js/app.js` (TeaVM JavaScript), `wasm/app.wasm` + `wasm/app.wasm-runtime.js` (TeaVM Wasm GC).
  A két backend ugyanazokból az asset-bemenetekből fordul, és a futtatókörnyezet az oldal könyvtárához
  képest relatív URL-eken tölti az asseteket és scripteket, ezért a két kimenet `assets/` és `scripts/`
  fái megosztva, egyszer szerepelnek; a `webDist` a fájllisták azonosságát ellenőrzi, és eltérésre
  elhasal. A `WEB-INF/web.xml` csak a plugin Jetty-szerveréhez kell, a Pages-kimenetbe nem kerül.
- Helyi futtatás: `./gradlew :web:webDist`, majd statikus fájlszerver a `web/build/dist/webapp/`
  könyvtárra (például `npx serve web/build/dist/webapp` vagy `python3 -m http.server` abban a könyvtárban).
  A `?backend=js|wasm` URL-kapcsolóval a backend kézzel választható; a betöltő a konzolra írja
  (`[loader] backend: …`), melyik buildet indítja, és Wasm-hiba esetén automatikusan a JS buildre
  vált (ugyancsak konzolnaplóval).
- Belépési pont: `codeworld.web.WebLauncher` → `codeworld.gdx.CodeWorldGame`, WebGL 2 (`useGL30 = true`).
- Döntések: `docs/decisions/0002-web-gl30-and-loader.md`, `docs/decisions/0019-web-wasm-gc.md`.
