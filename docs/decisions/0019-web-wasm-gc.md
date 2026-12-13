# 0019 – Web: Wasm GC build, funkciódetektálás és JS-visszaváltás (S2-21)

Dátum: 2026-12-12 · Story: S2-21 · Érintett: `web/`, `.github/workflows/pages.yml`

## Döntés

- A `gdxTeaVM {}` blokk a `js("release")` cél mellé `wasm("release")` célt is deklarál
  (gdx-teavm 1.6.2, TeaVM 0.15.0; mindkettő: `mainClass = codeworld.web.WebLauncher`,
  `generateIndexHtml = false`, `copyLoadingAsset = false`, `obfuscated = false`).
  A kimenetek: `build/dist/js/release/webapp` (`app.js`) és `build/dist/wasm/release/webapp`
  (`app.wasm`, `app.wasm-runtime.js` — a nem moduláris, globális futtatókörnyezet, mert a generált
  webapp-szerződés `TeaVM.wasmGC` globálist vár).
- A `webDist` mindkét plugin-célra épül, és egyetlen kiszolgálható fát állít össze,
  `build/dist/webapp/`: egy `index.html` a gyökérben, alatta `js/` és `wasm/` alkönyvtár a belépési
  binárisokkal, plusz megosztott `assets/` és `scripts/` a gyökérben. A `WEB-INF/web.xml` csak a plugin
  Jetty-szerveréhez kell, a Pages-kimenetbe nem kerül.
- Megosztott `assets/`/`scripts/`: a két backend ugyanazokból az asset-bemenetekből fordul, és a
  futtatókörnyezet (`AssetLoadImpl`: `baseUrl + "assets/"`, `"scripts/"`, ahol a base URL az oldal
  könyvtára a `WebDefaultBaseUrlProvider` szerint) az oldalhoz képest relatív URL-eken tölt — ezért
  a két fa tartalma definíció szerint azonos, és elég egyszer kiszolgálni. A `webDist` a két fa
  fájllistájának azonosságát ellenőrzi, és eltérésre (legfeljebb 10-10 fájl listázásával) elhasal.
  Üzemeltetési megjegyzés: a párhuzamos art-szálak a build közben is írhatnak az `assets/` alá —
  ilyenkor az ellenőrzés helyesen megbukik, és a `webDist`-et újra kell futtatni (a későbbi
  asset-szűrés nem törheti csendben a másik backendet).
- A build-hash (az `index.html` `@BUILD_HASH@` helyén és a `#build` feliratban) a három belépési
  bináris (`js/app.js`, `wasm/app.wasm`, `wasm/app.wasm-runtime.js`) összefűzött SHA-256-jának első
  8 hex jegye.
- Betöltő (`web/src/main/webapp/index.html`): a `?backend=js|wasm` kapcsoló felülbírál, különben
  `WebAssembly.validate` dönt egy 29 bájtos minimális modulon, amely GC-t (`struct` típus, `0x5f`)
  és referenciatípust (`ref.null extern`, `0xd0 0x70`) használ → Wasm GC (Chrome/Edge 119+,
  Firefox 120+), különben JS (Safari: JS). A folyamatjelző státuszsora kiírja a választott buildet
  (`… (Wasm GC)` / `… (JavaScript)`), és a választás a konzolon is megjelenik (`[loader] backend: …`).
- Wasm-indítás: `wasm/app.wasm-runtime.js` betöltése, `TeaVM.wasmGC.load(bytes)` a bájt-számlálva
  letöltött `wasm/app.wasm`-ból (a 0.15.0 futtatókörnyezet `load`ja `ArrayBufferView`-t is elfogad,
  így nincs kétszeri letöltés), majd `teavm.exports.main([])` — pontosan a plugin generált
  `index.html`-jének szerződése (`%MODE%` / `%JS_SCRIPT%`), kézzel megőrizve. Példányosítási vagy
  indítási hiba esetén a betöltő `console.error` naplóval `?backend=js`-re navigál (tiszta
  újraindítás: egy félig indult Wasm-alkalmazás nem maradhat a JS mögött); a JS-ág hibája marad a
  meglévő Újra-gombos képernyőn. Nincs hurok: a JS-ág nem navigál tovább.
- Helyi futtatás: `./gradlew :web:webDist`, majd statikus fájlszerver a `build/dist/webapp/`-re.
  A korábbi `gdx_teavm_web_js_release_run → webDist` huzalozás megszűnt: az a plugin saját
  célkönyvtárát szolgálná ki, amelyben az új egységes `index.html` már nincs ott.
- GitHub Pages: az artifact útvonal `web/build/dist/webapp`; a `sprintGate` változatlanul a
  `:web:webDist`-re épül, így mindkét webes célt építi. A gyökér `README.md` még a régi
  `dist/js/release/webapp` útvonalat írja — az orchestrátor hatásköre (nem `web/`).

## Determinizmus-teszt a Wasm-célra

A gdx-teavm 1.6.2 plugin nem ad böngészőben futó teszt-taszkot (csak fordítás/build/run/dev-server
taszkokat generál), ezért a Wasm-célra nincs külön determinizmus-teszt. Ez elfogadható, mert a
determinizmus forrása nem a backend: a `SplittableRandom`-emuláció (`web/.../emu/...`) ugyanazt a
Java-kódot adja mindkét célra, és a JVM-oldali `SplittableRandomTest` 205 seeddel, seed-enként
3000 összehasonlítással bizonyítja a JDK-val való bitegyezést. A Wasm-fordítás maga nem
véletlenszerű: ugyanaz a bemenet ugyanazt az `app.wasm`-ot adja.

## Mért csomagméretek (2026-12-12, `webDist`, build `8d35a2eb`)

- `js/app.js`: 5 518 536 bájt (5,3 MB)
- `wasm/app.wasm`: 4 719 236 bájt (4,5 MB)
- `wasm/app.wasm-runtime.js`: 38 486 bájt
- `dist/webapp` összesen: 117 152 725 bájt (~111,7 MB) — a megosztott `assets/` dominál (~107 MB),
  a két backend-bináris együtt ~10,3 MB. A megosztás nélkül ~222 MB lenne.
- A Wasm GC kimenet kisebb a JS-nél (4,5 vs 5,3 MB), és a modern böngészők ezt kapják.

## Füstteszt (fej nélküli Chromium + Playwright, valódi `dist/webapp`)

- JS-ág (`?backend=js`): a betöltő eltűnik, a játék fut (képkocka-aktivitás a konzol GL-üzeneteiben),
  `pageerror` nincs. Egyetlen konzolhiba: `HTTP 404: …/assets/startup-logo.png` — ez NEM S2-21-es
  regresszió: a `copyLoadingAsset = false` S1-13 óta érvényes (a logó a backend-web TeaVM-márkázott
  képe, kiszállítása hibás márkázás lenne), így az S1-es éles JS-buildben is ugyanígy 404-ezik.
  A játék a 3 újrapróbálkozás után továbblép. A logófájl pótlása a játékon nem változtatna (a
  betöltő logója helyett idegen márkajelzés jelenne meg), a javítás a játékoldali preload-logó
  saját assetre cserélése lenne — nem S2-21 hatáskör (S2-29/S2-12 felé mutat).
- Wasm-ág (automatikus választás, GC-képes Chromium): a betöltő lefut (detektálás, futtatókörnyezet,
  `app.wasm` fordítása, `main([])` hívása — mindez hiba nélkül), a játék az első képkockákban
  determinisztikusan összeomlik:
  `RuntimeError: dereferencing a null pointer` — `org.teavm.runtime.Fiber::isResuming`,
  hívója `WebWindow::onAnimationFrame` (a böngésző `requestAnimationFrame`-hívása).
  Kísérlet a hipotézis kizárására: a dist másolatát `startup-logo.png`-vel kiegészítve a 404
  megszűnik, az összeomlás BITEZONOS stackkel megmarad → a logó-404 nem ok, a hiba a WasmGC
  fiber-gépezet és a játék rAF-útvonala (preload/audio/menu-init valamelyike) között van.
  A betöltő és a csomagolás (S2-21) hibátlan; a javítás játékoldali (gdx/audio) vagy
  toolchain-frissítés (upstream 1.7.1 / TeaVM 0.15.0 → 0.17.1, de a spec 6. fejezete 1.6.2-t rögzít —
  spec-döntés kell hozzá). A Wasm-ág éles bekapcsolásáig a JS-ág a hibátlan alapértelmezés, és a
  betöltő minden Wasm-indítási hibánál automatikusan oda vált vissza.

## Helyesbítés (2026-12-13)

- A fenti JS-füstteszt csak konzolüzenetet nézett, képernyőképet nem. A JS-ág valójában fekete maradt: a gdx-teavm
  betöltője a hiányzó `startup-logo.png`-nál végleg megáll. A saját, átlátszó képet a `web/src/main/webapp/assets/` adja.
- A hangkalibráció egy átmásolt tömbbe olvasott, ezért −4800 mintát mért, és a `start()` hibája leállította a játékot.
  A csúcsot most a böngésző oldalán keressük; a zenei ütemezés hibája nem érheti el a játékciklust.
- Az alapértelmezett backend a JavaScript. A Wasm csak `?backend=wasm` kapcsolóval indul, és képkocka közbeni
  összeomlásnál is visszaáll JavaScriptre.
